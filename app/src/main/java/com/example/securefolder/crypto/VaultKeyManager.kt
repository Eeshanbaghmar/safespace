package com.example.securefolder.crypto

import com.example.securefolder.domain.model.DualVaultConfig
import com.example.securefolder.domain.model.SlotEnvelope
import com.example.securefolder.domain.model.SlotType
import com.example.securefolder.domain.model.UnlockedVaultSession
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

class VaultKeyManager(
    private val keystoreManager: KeystoreManager = KeystoreManager()
) {

    companion object {
        private val MAGIC_VERIFICATION_HEADER = "SafeSpaceVerificationHeaderV1.0".toByteArray(Charsets.UTF_8).let {
            val result = ByteArray(32)
            System.arraycopy(it, 0, result, 0, minOf(it.size, 32))
            result
        }
        private const val REAL_SLOT_BYTE: Byte = 0x01
        private const val DECOY_SLOT_BYTE: Byte = 0x02
    }

    /**
     * Creates a DualVaultConfig containing two slot envelopes in random order.
     * If decoyPin is null or blank, a dummy slot is created with random keys.
     */
    fun createDualVaultConfig(realPin: String, decoyPin: String?): DualVaultConfig {
        val realSlotEnvelope = createSlotEnvelope(
            pin = realPin,
            slotType = SlotType.REAL,
            slotId = "slot_${UUID.randomUUID()}"
        )

        val decoySlotEnvelope = if (!decoyPin.isNullOrBlank()) {
            createSlotEnvelope(
                pin = decoyPin,
                slotType = SlotType.DECOY,
                slotId = "slot_${UUID.randomUUID()}"
            )
        } else {
            // Dummy slot with random un-unlockable PIN
            val randomDummyPin = UUID.randomUUID().toString()
            createSlotEnvelope(
                pin = randomDummyPin,
                slotType = SlotType.DECOY,
                slotId = "slot_${UUID.randomUUID()}"
            )
        }

        // Randomize order of real and decoy slots
        val isRealFirst = SecureRandom().nextBoolean()
        val slots = if (isRealFirst) {
            listOf(realSlotEnvelope, decoySlotEnvelope)
        } else {
            listOf(decoySlotEnvelope, realSlotEnvelope)
        }

        return DualVaultConfig(slots = slots)
    }

    private fun createSlotEnvelope(
        pin: String,
        slotType: SlotType,
        slotId: String
    ): SlotEnvelope {
        val salt = CryptoUtils.generateRandomBytes(Argon2KeyDeriver.DEFAULT_SALT_LENGTH)
        val vaultDataKey = CryptoUtils.generateRandomBytes(CryptoUtils.KEY_SIZE_BYTES)

        // Build 65-byte plaintext payload
        val slotTypeByte = if (slotType == SlotType.REAL) REAL_SLOT_BYTE else DECOY_SLOT_BYTE
        val plaintextPayload = ByteArray(32 + 1 + 32)
        System.arraycopy(vaultDataKey, 0, plaintextPayload, 0, 32)
        plaintextPayload[32] = slotTypeByte
        System.arraycopy(MAGIC_VERIFICATION_HEADER, 0, plaintextPayload, 33, 32)

        // Derive K_pin using Argon2id
        val kPin = Argon2KeyDeriver.deriveKey(pin, salt)

        // Inner encryption: Encrypt plaintext payload with K_pin
        val pinEncryptedResult = CryptoUtils.encryptAesGcm(kPin, plaintextPayload)

        // Outer encryption: Encrypt (pinIv + pinCiphertext) with Keystore master key
        val combinedPinEncrypted = pinEncryptedResult.iv + pinEncryptedResult.ciphertext
        val keystoreEncryptedResult = keystoreManager.wrapWithKeystoreKey(combinedPinEncrypted)

        val base64Encoder = Base64.getEncoder()
        return SlotEnvelope(
            slotId = slotId,
            saltBase64 = base64Encoder.encodeToString(salt),
            iterations = Argon2KeyDeriver.DEFAULT_ITERATIONS,
            memoryKb = Argon2KeyDeriver.DEFAULT_MEMORY_KB,
            parallelism = Argon2KeyDeriver.DEFAULT_PARALLELISM,
            pinIvBase64 = base64Encoder.encodeToString(pinEncryptedResult.iv),
            keystoreIvBase64 = base64Encoder.encodeToString(keystoreEncryptedResult.iv),
            encryptedPayloadBase64 = base64Encoder.encodeToString(keystoreEncryptedResult.ciphertext)
        )
    }

    /**
     * Tries candidate PIN against both slots in dualVaultConfig using identical steps.
     * Returns UnlockedVaultSession if valid, null if failed.
     */
    fun unlockVault(candidatePin: String, dualVaultConfig: DualVaultConfig): UnlockedVaultSession? {
        for (slot in dualVaultConfig.slots) {
            val session = tryUnlockSlot(candidatePin, slot)
            if (session != null) {
                return session
            }
        }
        return null
    }

    private fun tryUnlockSlot(candidatePin: String, slot: SlotEnvelope): UnlockedVaultSession? {
        return try {
            val base64Decoder = Base64.getDecoder()
            val salt = base64Decoder.decode(slot.saltBase64)
            val keystoreIv = base64Decoder.decode(slot.keystoreIvBase64)
            val keystoreCiphertext = base64Decoder.decode(slot.encryptedPayloadBase64)

            // Step 1: Keystore unwrap
            val combinedPinEncrypted = keystoreManager.unwrapWithKeystoreKey(keystoreIv, keystoreCiphertext)
                ?: return null

            if (combinedPinEncrypted.size <= CryptoUtils.GCM_IV_LENGTH) return null
            val pinIv = combinedPinEncrypted.copyOfRange(0, CryptoUtils.GCM_IV_LENGTH)
            val pinCiphertext = combinedPinEncrypted.copyOfRange(CryptoUtils.GCM_IV_LENGTH, combinedPinEncrypted.size)

            // Step 2: Derive candidate K_pin with Argon2id
            val candidateKPin = Argon2KeyDeriver.deriveKey(
                pin = candidatePin,
                salt = salt,
                iterations = slot.iterations,
                memoryKb = slot.memoryKb,
                parallelism = slot.parallelism
            )

            // Step 3: Decrypt payload using K_pin
            val decryptedPayload = CryptoUtils.decryptAesGcm(candidateKPin, pinIv, pinCiphertext)
                ?: return null

            if (decryptedPayload.size != (32 + 1 + 32)) return null

            // Check magic verification bytes
            val magicBytes = ByteArray(32)
            System.arraycopy(decryptedPayload, 33, magicBytes, 0, 32)
            if (!magicBytes.contentEquals(MAGIC_VERIFICATION_HEADER)) {
                return null
            }

            // Extract vault key and slot type
            val vaultDataKey = ByteArray(32)
            System.arraycopy(decryptedPayload, 0, vaultDataKey, 0, 32)
            val slotTypeByte = decryptedPayload[32]
            val slotType = if (slotTypeByte == REAL_SLOT_BYTE) SlotType.REAL else SlotType.DECOY

            UnlockedVaultSession(slotType = slotType, vaultDataKey = vaultDataKey)
        } catch (e: Exception) {
            null
        }
    }
}
