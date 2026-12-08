package com.example.securefolder.data.session

import android.content.Context
import com.example.securefolder.crypto.CryptoUtils
import com.example.securefolder.crypto.KeystoreManager
import com.google.gson.Gson
import java.io.File
import kotlin.math.min

data class AttemptState(
    val failedAttemptCount: Int = 0,
    val lastFailedTimestamp: Long = 0L,
    val lockoutUntilTimestamp: Long = 0L
)

data class PendingIntruderLogEntry(
    val timestamp: Long,
    val attemptNumber: Int
)

class AttemptManager(
    private val rootDir: File,
    private val keystoreManager: KeystoreManager = KeystoreManager()
) {

    constructor(context: Context) : this(context.filesDir)

    private val gson = Gson()
    private val attemptsFile: File
        get() = File(rootDir, "vault_attempts.json")

    private val pendingLogsFile: File
        get() = File(rootDir, "pending_intruder_logs.enc")

    fun getAttemptState(): AttemptState {
        return try {
            if (!attemptsFile.exists()) return AttemptState()
            val json = attemptsFile.readText(Charsets.UTF_8)
            gson.fromJson(json, AttemptState::class.java) ?: AttemptState()
        } catch (_: Exception) {
            AttemptState()
        }
    }

    fun getRemainingLockoutSeconds(currentTime: Long = System.currentTimeMillis()): Long {
        val state = getAttemptState()
        if (state.lockoutUntilTimestamp <= currentTime) return 0L
        val diffMs = state.lockoutUntilTimestamp - currentTime
        return (diffMs / 1000L) + (if (diffMs % 1000L > 0) 1 else 0)
    }

    fun calculateDelaySeconds(failedCount: Int): Long {
        return when {
            failedCount <= 2 -> 0L
            failedCount == 3 -> 3L
            failedCount == 4 -> 10L
            failedCount == 5 -> 30L
            else -> {
                val exponent = min(failedCount - 6, 10)
                val delay = 60L * (1L shl exponent)
                min(delay, 900L) // Cap at 15 minutes
            }
        }
    }

    fun recordFailedAttempt(currentTime: Long = System.currentTimeMillis()): Long {
        val currentState = getAttemptState()
        val newCount = currentState.failedAttemptCount + 1
        val delaySeconds = calculateDelaySeconds(newCount)
        val lockoutUntil = currentTime + (delaySeconds * 1000L)

        val newState = AttemptState(
            failedAttemptCount = newCount,
            lastFailedTimestamp = currentTime,
            lockoutUntilTimestamp = lockoutUntil
        )

        attemptsFile.writeText(gson.toJson(newState), Charsets.UTF_8)

        // Record pending intruder log entry (timestamp + attempt number ONLY, zero secrets)
        recordPendingIntruderLog(PendingIntruderLogEntry(timestamp = currentTime, attemptNumber = newCount))

        return delaySeconds
    }

    fun recordSuccessfulUnlock() {
        val newState = AttemptState(
            failedAttemptCount = 0,
            lastFailedTimestamp = 0L,
            lockoutUntilTimestamp = 0L
        )
        attemptsFile.writeText(gson.toJson(newState), Charsets.UTF_8)
    }

    private fun recordPendingIntruderLog(entry: PendingIntruderLogEntry) {
        try {
            val currentLogs = getPendingIntruderLogs().toMutableList()
            currentLogs.add(entry)
            val json = gson.toJson(currentLogs)
            val jsonBytes = json.toByteArray(Charsets.UTF_8)

            val encrypted = keystoreManager.wrapWithKeystoreKey(jsonBytes)
            val payload = encrypted.iv + encrypted.ciphertext
            pendingLogsFile.writeBytes(payload)
        } catch (_: Exception) {
            // Pending log record error silently handled
        }
    }

    fun getPendingIntruderLogs(): List<PendingIntruderLogEntry> {
        return try {
            if (!pendingLogsFile.exists() || pendingLogsFile.length() <= CryptoUtils.GCM_IV_LENGTH) {
                return emptyList()
            }
            val payload = pendingLogsFile.readBytes()
            val iv = payload.copyOfRange(0, CryptoUtils.GCM_IV_LENGTH)
            val ciphertext = payload.copyOfRange(CryptoUtils.GCM_IV_LENGTH, payload.size)

            val decryptedJsonBytes = keystoreManager.unwrapWithKeystoreKey(iv, ciphertext) ?: return emptyList()
            val json = String(decryptedJsonBytes, Charsets.UTF_8)
            val array = gson.fromJson(json, Array<PendingIntruderLogEntry>::class.java)
            array?.toList() ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearPendingIntruderLogs() {
        if (pendingLogsFile.exists()) {
            pendingLogsFile.delete()
        }
    }
}
