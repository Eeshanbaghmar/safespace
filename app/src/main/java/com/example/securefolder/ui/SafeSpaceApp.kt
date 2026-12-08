package com.example.securefolder.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.securefolder.data.session.SessionManager
import com.example.securefolder.ui.home.HomeScreen
import com.example.securefolder.ui.lock.LockScreen
import com.example.securefolder.ui.setup.SetupScreen
import com.example.securefolder.ui.theme.SafeSpaceTheme

@Composable
fun SafeSpaceApp(sessionManager: SessionManager) {
    val isSetup by sessionManager.isSetupState.collectAsState()
    val session by sessionManager.sessionState.collectAsState()

    SafeSpaceTheme {
        when {
            !isSetup -> {
                SetupScreen(
                    onSetupComplete = { realPin, decoyPin ->
                        sessionManager.setupVault(realPin, decoyPin)
                    }
                )
            }
            session == null -> {
                val initialLockout = sessionManager.attemptManager.getRemainingLockoutSeconds()
                LockScreen(
                    onUnlockAttempt = { pin ->
                        sessionManager.unlock(pin)
                    },
                    initialLockoutSeconds = initialLockout
                )
            }
            else -> {
                HomeScreen(
                    session = session!!,
                    onChangePins = { currentPin, newRealPin, newDecoyPin ->
                        sessionManager.changePins(currentPin, newRealPin, newDecoyPin)
                    },
                    onResetVault = {
                        sessionManager.resetVault()
                    },
                    onLockClick = {
                        sessionManager.lock()
                    }
                )
            }
        }
    }
}
