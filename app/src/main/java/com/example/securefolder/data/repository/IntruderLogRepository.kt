package com.example.securefolder.data.repository

import android.content.Context
import com.example.securefolder.crypto.CryptoUtils
import com.example.securefolder.data.session.PendingIntruderLogEntry
import com.google.gson.Gson
import java.io.File
import java.util.UUID

data class IntruderLogRecord(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long,
    val attemptNumber: Int
)

class IntruderLogRepository(private val rootDir: File) {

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

    fun loadIntruderLogs(slotId: String, vaultKey: ByteArray): List<IntruderLogRecord> {
        return try {
            val slotDir = getSlotDirectory(slotId)
            val file = File(slotDir, "intruder_logs.enc")
            if (!file.exists() || file.length() <= CryptoUtils.GCM_IV_LENGTH) {
                return emptyList()
            }

            val payload = file.readBytes()
            val iv = payload.copyOfRange(0, CryptoUtils.GCM_IV_LENGTH)
            val ciphertext = payload.copyOfRange(CryptoUtils.GCM_IV_LENGTH, payload.size)

            val decryptedJsonBytes = CryptoUtils.decryptAesGcm(vaultKey, iv, ciphertext) ?: return emptyList()
            val json = String(decryptedJsonBytes, Charsets.UTF_8)
            val array = gson.fromJson(json, Array<IntruderLogRecord>::class.java)
            array?.toList() ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveIntruderLogs(slotId: String, vaultKey: ByteArray, logs: List<IntruderLogRecord>) {
        val slotDir = getSlotDirectory(slotId)
        val file = File(slotDir, "intruder_logs.enc")

        val json = gson.toJson(logs)
        val jsonBytes = json.toByteArray(Charsets.UTF_8)

        val encrypted = CryptoUtils.encryptAesGcm(vaultKey, jsonBytes)
        val payload = encrypted.iv + encrypted.ciphertext
        file.writeBytes(payload)
    }

    fun mergePendingLogs(slotId: String, vaultKey: ByteArray, pendingLogs: List<PendingIntruderLogEntry>) {
        if (pendingLogs.isEmpty()) return
        val currentLogs = loadIntruderLogs(slotId, vaultKey).toMutableList()
        for (pending in pendingLogs) {
            currentLogs.add(
                IntruderLogRecord(
                    timestamp = pending.timestamp,
                    attemptNumber = pending.attemptNumber
                )
            )
        }
        saveIntruderLogs(slotId, vaultKey, currentLogs)
    }

    fun clearIntruderLogs(slotId: String, vaultKey: ByteArray) {
        val slotDir = getSlotDirectory(slotId)
        val file = File(slotDir, "intruder_logs.enc")
        if (file.exists()) {
            file.delete()
        }
    }
}
