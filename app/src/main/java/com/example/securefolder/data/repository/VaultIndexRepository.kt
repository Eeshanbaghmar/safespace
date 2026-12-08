package com.example.securefolder.data.repository

import android.content.Context
import com.example.securefolder.crypto.CryptoUtils
import com.example.securefolder.domain.model.VaultIndex
import com.google.gson.Gson
import java.io.File

class VaultIndexRepository(private val rootDir: File) {

    constructor(context: Context) : this(context.filesDir)

    private val gson = Gson()

    private fun getSlotDirectory(slotId: String): File {
        val safeSlotId = slotId.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
        val dir = File(rootDir, "vault_data_$safeSlotId")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun loadIndex(slotId: String, vaultKey: ByteArray): VaultIndex {
        return try {
            val slotDir = getSlotDirectory(slotId)
            val indexFile = File(slotDir, "index.enc")
            if (!indexFile.exists() || indexFile.length() <= CryptoUtils.GCM_IV_LENGTH) {
                return VaultIndex()
            }

            val filePayload = indexFile.readBytes()
            val iv = filePayload.copyOfRange(0, CryptoUtils.GCM_IV_LENGTH)
            val ciphertext = filePayload.copyOfRange(CryptoUtils.GCM_IV_LENGTH, filePayload.size)

            val decryptedJsonBytes = CryptoUtils.decryptAesGcm(vaultKey, iv, ciphertext)
                ?: return VaultIndex()

            val jsonString = String(decryptedJsonBytes, Charsets.UTF_8)
            gson.fromJson(jsonString, VaultIndex::class.java) ?: VaultIndex()
        } catch (_: Exception) {
            VaultIndex()
        }
    }

    fun saveIndex(slotId: String, vaultKey: ByteArray, index: VaultIndex) {
        val slotDir = getSlotDirectory(slotId)
        val indexFile = File(slotDir, "index.enc")

        val jsonString = gson.toJson(index)
        val jsonBytes = jsonString.toByteArray(Charsets.UTF_8)

        val encryptedResult = CryptoUtils.encryptAesGcm(vaultKey, jsonBytes)
        val filePayload = encryptedResult.iv + encryptedResult.ciphertext
        indexFile.writeBytes(filePayload)
    }
}
