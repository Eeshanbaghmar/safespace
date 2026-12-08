package com.example.securefolder.data.session

import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.securefolder.crypto.VaultKeyManager
import com.example.securefolder.data.repository.IntruderLogRepository
import com.example.securefolder.data.repository.VaultRepository
import com.example.securefolder.domain.model.SlotType
import com.example.securefolder.domain.model.UnlockedVaultSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Arrays

sealed class UnlockResult {
    object Success : UnlockResult()
    object InvalidPin : UnlockResult()
    data class Lockout(val remainingSeconds: Long) : UnlockResult()
}

class SessionManager(
    private val context: Context,
    private val vaultRepository: VaultRepository = VaultRepository(context),
    private val vaultKeyManager: VaultKeyManager = VaultKeyManager(),
    val attemptManager: AttemptManager = AttemptManager(context),
    val intruderLogRepository: IntruderLogRepository = IntruderLogRepository(context)
) : DefaultLifecycleObserver {

    private val _sessionState = MutableStateFlow<UnlockedVaultSession?>(null)
    val sessionState: StateFlow<UnlockedVaultSession?> = _sessionState.asStateFlow()

    private val _isSetupState = MutableStateFlow(vaultRepository.isVaultSetup())
    val isSetupState: StateFlow<Boolean> = _isSetupState.asStateFlow()

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    fun isSetup(): Boolean = vaultRepository.isVaultSetup()

    fun setupVault(realPin: String, decoyPin: String?): Boolean {
        val config = vaultKeyManager.createDualVaultConfig(realPin, decoyPin)
        vaultRepository.saveDualVaultConfig(config)
        _isSetupState.value = true

        attemptManager.recordSuccessfulUnlock()

        val session = vaultKeyManager.unlockVault(realPin, config)
        if (session != null) {
            setSession(session)
            return true
        }
        return false
    }

    fun unlock(pin: String): UnlockResult {
        val lockoutSeconds = attemptManager.getRemainingLockoutSeconds()
        if (lockoutSeconds > 0) {
            return UnlockResult.Lockout(lockoutSeconds)
        }

        val config = vaultRepository.getDualVaultConfig() ?: return UnlockResult.InvalidPin
        val session = vaultKeyManager.unlockVault(pin, config)

        if (session != null) {
            attemptManager.recordSuccessfulUnlock()

            if (session.slotType == SlotType.REAL) {
                // Merge pending intruder logs into REAL vault storage
                val pendingLogs = attemptManager.getPendingIntruderLogs()
                if (pendingLogs.isNotEmpty()) {
                    intruderLogRepository.mergePendingLogs("active_slot", session.vaultDataKey, pendingLogs)
                    attemptManager.clearPendingIntruderLogs()
                }
            }

            setSession(session)
            return UnlockResult.Success
        } else {
            attemptManager.recordFailedAttempt()
            val newLockout = attemptManager.getRemainingLockoutSeconds()
            return if (newLockout > 0) UnlockResult.Lockout(newLockout) else UnlockResult.InvalidPin
        }
    }

    fun changePins(currentPin: String, newRealPin: String, newDecoyPin: String?): Boolean {
        val currentSession = _sessionState.value ?: return false
        val config = vaultRepository.getDualVaultConfig() ?: return false
        val verifySession = vaultKeyManager.unlockVault(currentPin, config) ?: return false

        if (verifySession.slotType != currentSession.slotType) return false

        val newConfig = vaultKeyManager.createDualVaultConfig(newRealPin, newDecoyPin)
        vaultRepository.saveDualVaultConfig(newConfig)
        return true
    }

    fun resetVault() {
        lock()
        vaultRepository.resetVault()
        attemptManager.recordSuccessfulUnlock()
        attemptManager.clearPendingIntruderLogs()
        _isSetupState.value = false
    }

    fun lock() {
        val current = _sessionState.value
        if (current != null) {
            Arrays.fill(current.vaultDataKey, 0.toByte())
        }
        _sessionState.value = null
    }

    private fun setSession(session: UnlockedVaultSession) {
        lock()
        _sessionState.value = session
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        lock()
    }
}
