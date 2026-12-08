package com.example.securefolder.data.storage

import android.content.Context
import com.example.securefolder.crypto.CryptoUtils
import com.example.securefolder.crypto.PaddingUtils
import java.io.File
import java.util.UUID

data class VaultFileResult(
    val fileName: String,
    val originalSize: Long,
    val paddedSize: Long
)

class EncryptedFileStorage(private val rootDir: File) {

    constructor(context: Context) : this(context.filesDir)

    private fun getSlotDirectory(slotId: String): File {
        val safeSlotId = slotId.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
        val dir = File(rootDir, "vault_data_$safeSlotId")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun writeEncryptedFile(slotId: String, vaultKey: ByteArray, data: ByteArray): VaultFileResult {
        val slotDir = getSlotDirectory(slotId)
        val randomFileName = "${UUID.randomUUID()}.enc"
        val targetFile = File(slotDir, randomFileName)

        val paddedBytes = PaddingUtils.padPayload(data)
        val encryptedResult = CryptoUtils.encryptAesGcm(vaultKey, paddedBytes)

        val filePayload = encryptedResult.iv + encryptedResult.ciphertext
        targetFile.writeBytes(filePayload)

        return VaultFileResult(
            fileName = randomFileName,
            originalSize = data.size.toLong(),
            paddedSize = paddedBytes.size.toLong()
        )
    }

    fun readDecryptedFile(slotId: String, vaultKey: ByteArray, fileName: String): ByteArray? {
        return try {
            val slotDir = getSlotDirectory(slotId)
            val file = File(slotDir, fileName)
            if (!file.exists()) return null

            val filePayload = file.readBytes()
            if (filePayload.size <= CryptoUtils.GCM_IV_LENGTH) return null

            val iv = filePayload.copyOfRange(0, CryptoUtils.GCM_IV_LENGTH)
            val ciphertext = filePayload.copyOfRange(CryptoUtils.GCM_IV_LENGTH, filePayload.size)

            val paddedBytes = CryptoUtils.decryptAesGcm(vaultKey, iv, ciphertext) ?: return null
            PaddingUtils.unpadPayload(paddedBytes)
        } catch (_: Exception) {
            null
        }
    }

    fun deleteFile(slotId: String, fileName: String): Boolean {
        val slotDir = getSlotDirectory(slotId)
        val file = File(slotDir, fileName)
        return if (file.exists()) file.delete() else false
    }

    fun deleteSlotDirectory(slotId: String): Boolean {
        val slotDir = getSlotDirectory(slotId)
        return slotDir.deleteRecursively()
    }
}
