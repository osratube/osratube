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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvPinDots
import com.osratube.tv.ui.components.TvPinKeypad
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.theme.TvError
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvPinSetupScreen(
    title: String,
    subtitle: String,
    rejectDefault: Boolean,
    onComplete: (String) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler { onCancel() }

    TvScreenFrame {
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
            TvPinSetupContent(
                title = title,
                subtitle = subtitle,
                rejectDefault = rejectDefault,
                onComplete = onComplete,
            )
        }
    }
}

@Composable
fun TvPinSetupContent(
    title: String,
    subtitle: String,
    rejectDefault: Boolean,
    onComplete: (String) -> Unit,
) {
    var stage by rememberSaveable { mutableIntStateOf(0) }
    var firstPin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }

    fun submitDigit(digit: String) {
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

    Row(
        modifier = Modifier
            .widthIn(max = 820.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(
                    if (stage == 0) R.string.pin_enter_title else R.string.pin_confirm_title,
                ),
                style = MaterialTheme.typography.titleLarge,
                color = TvTextPrimary,
            )

            Spacer(Modifier.height(12.dp))

            TvPinDots(filled = if (stage == 0) firstPin.length else confirmPin.length)

            Spacer(Modifier.height(10.dp))

            Text(
                text = if (errorRes != null) stringResource(errorRes!!) else "",
                style = MaterialTheme.typography.bodyLarge,
                color = TvError,
            )
        }

        TvPinKeypad(
            enabled = true,
            onDigit = { digit -> submitDigit(digit) },
            onClear = {
                if (stage == 0) firstPin = "" else confirmPin = ""
                errorRes = null
            },
            onBackspace = {
                if (stage == 0) {
                    firstPin = firstPin.dropLast(1)
                } else {
                    confirmPin = confirmPin.dropLast(1)
                }
                errorRes = null
            },
        )
    }
}
