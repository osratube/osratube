package com.osratube.tv.ui.screens.pin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.security.PinManager
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvPinDots
import com.osratube.tv.ui.components.TvPinKeypad
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.theme.TvError
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

enum class TvPinMode {
    Verify,
    Setup,
}

/**
 * Unified PIN screen component for Android TV.
 *
 * Supports two modes:
 * - [TvPinMode.Verify]: Enter 4-digit PIN, check against [verifyPin]. Lockout after 5 failed attempts
 *   handled by [isLockedOut]. Never logs PIN.
 * - [TvPinMode.Setup]: Two-stage setup (enter + confirm). Optional [rejectDefault] forbids "0000".
 *   Calls [onComplete] with confirmed PIN for hashing.
 */
@Composable
fun TvUnifiedPinScreen(
    mode: TvPinMode,
    title: String,
    subtitle: String,
    onCancel: () -> Unit,
    onComplete: (String) -> Unit = {},
    verifyPin: ((String) -> Boolean)? = null,
    isLockedOut: (() -> Boolean)? = null,
    rejectDefault: Boolean = false,
    modifier: Modifier = Modifier,
) {
    BackHandler { onCancel() }

    TvScreenFrame(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
        ) {
            TvSecondaryButton(onClick = onCancel) {
                Text(stringResource(R.string.back))
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            TvUnifiedPinContent(
                mode = mode,
                title = title,
                subtitle = subtitle,
                onComplete = onComplete,
                verifyPin = verifyPin,
                isLockedOut = isLockedOut,
                rejectDefault = rejectDefault,
            )
        }
    }
}

@Composable
fun TvUnifiedPinContent(
    mode: TvPinMode,
    title: String,
    subtitle: String,
    onComplete: (String) -> Unit = {},
    verifyPin: ((String) -> Boolean)? = null,
    isLockedOut: (() -> Boolean)? = null,
    rejectDefault: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // ── Verify Mode State ─────────────────────────────────────────────────────
    var verifyDigits by rememberSaveable { mutableStateOf("") }
    var locked by remember { mutableStateOf(isLockedOut?.invoke() == true) }

    // ── Setup Mode State ──────────────────────────────────────────────────────
    var stage by rememberSaveable { mutableIntStateOf(0) } // 0 = first PIN, 1 = confirm PIN
    var firstPin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }

    // ── Shared Error State ────────────────────────────────────────────────────
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }

    // Lockout polling (persisted in PinManager/ProfilePinManager)
    if (mode == TvPinMode.Verify && isLockedOut != null) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(1_000L)
                locked = isLockedOut.invoke()
            }
        }
    }

    fun submitDigit(digit: String) {
        if (mode == TvPinMode.Verify) {
            if (locked) return
            val next = verifyDigits + digit
            verifyDigits = next
            errorRes = null

            if (next.length != 4) return

            if (isLockedOut?.invoke() == true) {
                locked = true
                verifyDigits = ""
                return
            }

            val isCorrect = verifyPin?.invoke(next) == true
            if (isCorrect) {
                onComplete(next)
            } else {
                errorRes = R.string.pin_incorrect
                verifyDigits = ""
                locked = isLockedOut?.invoke() == true
            }
        } else {
            // Setup Mode
            errorRes = null
            if (stage == 0) {
                if (firstPin.length >= 4) return
                val next = firstPin + digit
                firstPin = next
                if (next.length == 4) {
                    if (rejectDefault && next == PinManager.DEFAULT_PIN) {
                        errorRes = R.string.pin_default_forbidden
                        firstPin = ""
                    } else {
                        stage = 1
                        confirmPin = ""
                    }
                }
            } else {
                if (confirmPin.length >= 4) return
                val next = confirmPin + digit
                confirmPin = next
                if (next.length == 4) {
                    if (next == firstPin) {
                        onComplete(firstPin)
                    } else {
                        errorRes = R.string.pin_mismatch
                        stage = 0
                        firstPin = ""
                        confirmPin = ""
                    }
                }
            }
        }
    }

    Row(
        modifier = modifier
            .widthIn(max = 820.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left Column: Titles, stage indicator, dots, error message
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = TvTextPrimary,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
            )

            if (mode == TvPinMode.Setup) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(
                        if (stage == 0) R.string.pin_enter_title else R.string.pin_confirm_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary,
                )
            }

            Spacer(Modifier.height(16.dp))

            val dotsFilled = if (mode == TvPinMode.Verify) {
                verifyDigits.length
            } else {
                if (stage == 0) firstPin.length else confirmPin.length
            }
            TvPinDots(filled = dotsFilled)

            Spacer(Modifier.height(12.dp))

            val errorText = when {
                locked -> stringResource(R.string.pin_locked)
                errorRes != null -> stringResource(errorRes!!)
                else -> ""
            }
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodyLarge,
                color = TvError,
            )
        }

        // Right Column: 3x4 Keypad (all 12 keys visible at 960x540dp)
        TvPinKeypad(
            enabled = !locked,
            onDigit = { digit -> submitDigit(digit) },
            onClear = {
                if (mode == TvPinMode.Verify) {
                    verifyDigits = ""
                } else {
                    if (stage == 0) firstPin = "" else confirmPin = ""
                }
                errorRes = null
            },
            onBackspace = {
                if (mode == TvPinMode.Verify) {
                    verifyDigits = verifyDigits.dropLast(1)
                } else {
                    if (stage == 0) {
                        firstPin = firstPin.dropLast(1)
                    } else {
                        confirmPin = confirmPin.dropLast(1)
                    }
                }
                errorRes = null
            },
        )
    }
}
