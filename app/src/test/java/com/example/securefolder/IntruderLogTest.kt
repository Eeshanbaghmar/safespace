package com.example.securefolder

import com.example.securefolder.crypto.CryptoUtils
import com.example.securefolder.data.repository.IntruderLogRepository
import com.example.securefolder.data.session.AttemptManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class IntruderLogTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var rootDir: File
    private lateinit var attemptManager: AttemptManager
    private lateinit var intruderLogRepository: IntruderLogRepository
    private val realSlotKey = CryptoUtils.generateRandomBytes(32)
    private val decoySlotKey = CryptoUtils.generateRandomBytes(32)
    private val realSlotId = "real_slot_0"
    private val decoySlotId = "decoy_slot_1"

    @Before
    fun setup() {
        rootDir = tempFolder.newFolder()
        attemptManager = AttemptManager(rootDir)
        intruderLogRepository = IntruderLogRepository(rootDir)
    }

    @Test
    fun testPendingLogRecordingAndMergingToRealVault() {
        val now = System.currentTimeMillis()
        attemptManager.recordFailedAttempt(now)
        attemptManager.recordFailedAttempt(now + 1000)

        val pending = attemptManager.getPendingIntruderLogs()
        assertEquals(2, pending.size)
        assertEquals(1, pending[0].attemptNumber)
        assertEquals(2, pending[1].attemptNumber)

        // Merge pending logs into REAL vault
        intruderLogRepository.mergePendingLogs(realSlotId, realSlotKey, pending)
        attemptManager.clearPendingIntruderLogs()

        val realLogs = intruderLogRepository.loadIntruderLogs(realSlotId, realSlotKey)
        assertEquals(2, realLogs.size)
        assertEquals(1, realLogs[0].attemptNumber)

        // Verify pending logs are cleared
        assertTrue(attemptManager.getPendingIntruderLogs().isEmpty())
    }

    @Test
    fun testDecoyVaultContainsZeroIntruderLogs() {
        // Decoy slot index and log repository should return empty logs
        val decoyLogs = intruderLogRepository.loadIntruderLogs(decoySlotId, decoySlotKey)
        assertTrue(decoyLogs.isEmpty())
    }
}
