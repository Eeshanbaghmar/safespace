package com.example.securefolder.domain.model

enum class SlotType {
    REAL,
    DECOY
}

data class SlotEnvelope(
    val slotId: String,
    val saltBase64: String,
    val iterations: Int,
    val memoryKb: Int,
    val parallelism: Int,
    val pinIvBase64: String,
    val keystoreIvBase64: String,
    val encryptedPayloadBase64: String
)

data class DualVaultConfig(
    val slots: List<SlotEnvelope>
)

data class UnlockedVaultSession(
    val slotType: SlotType,
    val vaultDataKey: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as UnlockedVaultSession
        if (slotType != other.slotType) return false
        if (!vaultDataKey.contentEquals(other.vaultDataKey)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = slotType.hashCode()
        result = 31 * result + vaultDataKey.contentHashCode()
        return result
    }
}
