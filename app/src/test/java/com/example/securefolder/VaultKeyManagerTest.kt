package com.example.securefolder

import com.example.securefolder.crypto.VaultKeyManager
import com.example.securefolder.domain.model.SlotType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class VaultKeyManagerTest {

    private val vaultKeyManager = VaultKeyManager()

    @Test
    fun testDualSlotCreationStructureIdentity() {
        val realPin = "123456"
        val decoyPin = "654321"

        val config = vaultKeyManager.createDualVaultConfig(realPin, decoyPin)

        assertEquals(2, config.slots.size)

        val slot0 = config.slots[0]
        val slot1 = config.slots[1]

        // Enforce structural identity: payload lengths and parameters must match identically
        assertEquals(slot0.encryptedPayloadBase64.length, slot1.encryptedPayloadBase64.length)
        assertEquals(slot0.saltBase64.length, slot1.saltBase64.length)
        assertEquals(slot0.pinIvBase64.length, slot1.pinIvBase64.length)
        assertEquals(slot0.keystoreIvBase64.length, slot1.keystoreIvBase64.length)
        assertEquals(slot0.iterations, slot1.iterations)
        assertEquals(slot0.memoryKb, slot1.memoryKb)
        assertEquals(slot0.parallelism, slot1.parallelism)
    }

    @Test
    fun testUnlockWithRealAndDecoyPins() {
        val realPin = "123456"
        val decoyPin = "654321"

        val config = vaultKeyManager.createDualVaultConfig(realPin, decoyPin)

        val realSession = vaultKeyManager.unlockVault(realPin, config)
        assertNotNull(realSession)
        assertEquals(SlotType.REAL, realSession!!.slotType)

        val decoySession = vaultKeyManager.unlockVault(decoyPin, config)
        assertNotNull(decoySession)
        assertEquals(SlotType.DECOY, decoySession!!.slotType)
    }

    @Test
    fun testWrongPinFailsUnlock() {
        val realPin = "123456"
        val decoyPin = "654321"

        val config = vaultKeyManager.createDualVaultConfig(realPin, decoyPin)

        val wrongSession = vaultKeyManager.unlockVault("999999", config)
        assertNull(wrongSession)
    }

    @Test
    fun testNoDecoyPinStillCreatesTwoSlots() {
        val realPin = "123456"

        val config = vaultKeyManager.createDualVaultConfig(realPin, decoyPin = null)

        assertEquals(2, config.slots.size)
        assertEquals(config.slots[0].encryptedPayloadBase64.length, config.slots[1].encryptedPayloadBase64.length)

        val realSession = vaultKeyManager.unlockVault(realPin, config)
        assertNotNull(realSession)
        assertEquals(SlotType.REAL, realSession!!.slotType)
    }
}
