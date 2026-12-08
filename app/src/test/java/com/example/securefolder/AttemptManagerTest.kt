package com.example.securefolder

import com.example.securefolder.data.session.AttemptManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AttemptManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var attemptManager: AttemptManager

    @Before
    fun setup() {
        val rootDir = tempFolder.newFolder()
        attemptManager = AttemptManager(rootDir)
    }

    @Test
    fun testDelayCalculations() {
        assertEquals(0L, attemptManager.calculateDelaySeconds(1))
        assertEquals(0L, attemptManager.calculateDelaySeconds(2))
        assertEquals(3L, attemptManager.calculateDelaySeconds(3))
        assertEquals(10L, attemptManager.calculateDelaySeconds(4))
        assertEquals(30L, attemptManager.calculateDelaySeconds(5))
        assertEquals(60L, attemptManager.calculateDelaySeconds(6))
        assertEquals(120L, attemptManager.calculateDelaySeconds(7))
    }

    @Test
    fun testFailedAttemptRecordingAndPersistence() {
        val now = System.currentTimeMillis()

        val delay = attemptManager.recordFailedAttempt(now)
        assertEquals(0L, delay)
        assertEquals(1, attemptManager.getAttemptState().failedAttemptCount)

        attemptManager.recordFailedAttempt(now)
        attemptManager.recordFailedAttempt(now) // 3rd attempt

        val state = attemptManager.getAttemptState()
        assertEquals(3, state.failedAttemptCount)

        val remaining = attemptManager.getRemainingLockoutSeconds(now + 1000)
        assertTrue(remaining > 0)
    }

    @Test
    fun testSuccessfulUnlockResetsAttempts() {
        val now = System.currentTimeMillis()
        attemptManager.recordFailedAttempt(now)
        attemptManager.recordFailedAttempt(now)
        attemptManager.recordFailedAttempt(now)

        assertEquals(3, attemptManager.getAttemptState().failedAttemptCount)

        attemptManager.recordSuccessfulUnlock()
        assertEquals(0, attemptManager.getAttemptState().failedAttemptCount)
        assertEquals(0L, attemptManager.getRemainingLockoutSeconds(now))
    }
}
