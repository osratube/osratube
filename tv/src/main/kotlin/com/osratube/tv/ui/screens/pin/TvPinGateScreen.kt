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
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.TvPinDots
import com.osratube.tv.ui.components.TvPinKeypad
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.theme.TvError
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay

@Composable
fun TvPinGateScreen(
    title: String,
    subtitle: String,
    onCancel: () -> Unit,
    verifyPin: (String) -> Boolean,
    isLockedOut: () -> Boolean,
    onSuccess: () -> Unit,
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var errorRes by rememberSaveable { mutableStateOf<Int?>(null) }
    var locked by remember { mutableStateOf(isLockedOut()) }

    BackHandler { onCancel() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            locked = isLockedOut()
        }
    }

    fun submitDigit(digit: String) {
        if (locked) return

        val next = pin + digit
        pin = next
        errorRes = null

        if (next.length != 4) return

        if (isLockedOut()) {
            locked = true
            pin = ""
            return
        }

        if (verifyPin(next)) {
            onSuccess()
        } else {
            errorRes = R.string.pin_incorrect
            pin = ""
            locked = isLockedOut()
        }
    }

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

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                    )

                    Spacer(Modifier.height(24.dp))

                    TvPinDots(filled = pin.length)

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = when {
                            locked -> stringResource(R.string.pin_locked)
                            errorRes != null -> stringResource(errorRes!!)
                            else -> ""
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvError,
                    )
                }

                TvPinKeypad(
                    enabled = !locked,
                    onDigit = { digit -> submitDigit(digit) },
                    onClear = {
                        pin = ""
                        errorRes = null
                    },
                    onBackspace = {
                        pin = pin.dropLast(1)
                        errorRes = null
                    },
                )
            }
        }
    }
}
