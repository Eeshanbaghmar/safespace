package com.example.securefolder.ui.lock

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.securefolder.data.session.UnlockResult
import kotlinx.coroutines.delay

@Composable
fun LockScreen(
    onUnlockAttempt: (pin: String) -> UnlockResult,
    initialLockoutSeconds: Long = 0L
) {
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableLongStateOf(initialLockoutSeconds) }

    LaunchedEffect(lockoutSeconds) {
        while (lockoutSeconds > 0) {
            delay(1000)
            lockoutSeconds -= 1
        }
    }

    val isLockout = lockoutSeconds > 0

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 28.dp)
            ) {
                // Shield / Lock Badge
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isLockout) "⏳" else "🔒",
                        fontSize = 32.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "SafeSpace",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (isLockout) "Vault Temporarily Locked" else "Enter PIN to unlock encrypted vault",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isLockout) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(28.dp))

                // PIN Mask Display Dots
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val dotCount = maxOf(6, enteredPin.length)
                    for (i in 0 until dotCount) {
                        val isFilled = i < enteredPin.length
                        val dotColor by animateColorAsState(
                            targetValue = if (isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            animationSpec = tween(durationMillis = 150),
                            label = "dotColor"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            animationSpec = tween(durationMillis = 150),
                            label = "borderColor"
                        )

                        Box(
                            modifier = Modifier
                                .padding(horizontal = 7.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                                .border(BorderStroke(1.5.dp, borderColor), CircleShape)
                        )
                    }
                }

                if (isLockout) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "Too many failed attempts.\nTry again in $lockoutSeconds seconds",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                } else if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Numeric Keypad
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val keys = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "OK")
                )

                for (row in keys) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (key in row) {
                            val buttonColor = when {
                                isLockout -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                key == "OK" -> MaterialTheme.colorScheme.primary
                                key == "C" -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surface
                            }

                            val textColor = when {
                                isLockout -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                key == "OK" -> MaterialTheme.colorScheme.onPrimary
                                key == "C" -> MaterialTheme.colorScheme.onErrorContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            val border = when {
                                isLockout -> null
                                key == "OK" -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                                key == "C" -> BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            }

                            Surface(
                                onClick = {
                                    if (isLockout) return@Surface
                                    errorMessage = null
                                    when (key) {
                                        "C" -> {
                                            if (enteredPin.isNotEmpty()) {
                                                enteredPin = enteredPin.dropLast(1)
                                            }
                                        }
                                        "OK" -> {
                                            if (enteredPin.length < 6) {
                                                errorMessage = "PIN must be at least 6 digits"
                                            } else {
                                                when (val result = onUnlockAttempt(enteredPin)) {
                                                    is UnlockResult.Success -> {
                                                        // Unlocked
                                                    }
                                                    is UnlockResult.InvalidPin -> {
                                                        errorMessage = "Invalid PIN"
                                                        enteredPin = ""
                                                    }
                                                    is UnlockResult.Lockout -> {
                                                        lockoutSeconds = result.remainingSeconds
                                                        errorMessage = "Too many failed attempts"
                                                        enteredPin = ""
                                                    }
                                                }
                                            }
                                        }
                                        else -> {
                                            if (enteredPin.length < 12) {
                                                enteredPin += key
                                            }
                                        }
                                    }
                                },
                                enabled = !isLockout,
                                shape = CircleShape,
                                color = buttonColor,
                                border = border,
                                shadowElevation = if (!isLockout && key == "OK") 4.dp else 1.dp,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = key,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
