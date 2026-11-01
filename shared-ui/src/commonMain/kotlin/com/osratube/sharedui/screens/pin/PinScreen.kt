package com.osratube.sharedui.screens.pin

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.sharedui.components.KeypadButton
import com.osratube.sharedui.resources.Res
import com.osratube.sharedui.resources.cancel
import com.osratube.sharedui.resources.enter_pin_title
import com.osratube.sharedui.resources.ic_backspace
import com.osratube.sharedui.resources.ic_close
import com.osratube.sharedui.resources.pin_incorrect
import com.osratube.sharedui.resources.pin_keyboard_hint
import com.osratube.sharedui.resources.pin_lockout
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.DividerNeutral
import com.osratube.sharedui.theme.ErrorRed
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private enum class PinError {
    INCORRECT,
    LOCKED
}

@Composable
fun PinScreen(
    title: String? = null,
    onCancel: () -> Unit,
    onSuccess: () -> Unit,
    verifyPin: (String) -> Boolean,
    isLockedOut: () -> Boolean = { false }
) {
    val focusRequester = remember { FocusRequester() }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<PinError?>(null) }

    val cancelText = stringResource(Res.string.cancel)
    val incorrectText = stringResource(Res.string.pin_incorrect)
    val lockoutText = stringResource(Res.string.pin_lockout)
    val effectiveTitle = title ?: stringResource(Res.string.enter_pin_title)

    fun submitIfComplete(value: String) {
        if (value.length != 4) return
        if (isLockedOut()) {
            error = PinError.LOCKED
            pin = ""
            return
        }
        if (verifyPin(value)) {
            onSuccess()
        } else {
            error = PinError.INCORRECT
            pin = ""
        }
    }

    fun addDigit(digit: String) {
        if (isLockedOut()) {
            error = PinError.LOCKED
            return
        }
        if (pin.length >= 4) return
        val updated = pin + digit
        pin = updated
        error = null
        submitIfComplete(updated)
    }

    fun removeLast() {
        if (pin.isNotEmpty()) {
            pin = pin.dropLast(1)
            error = null
        }
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        event.key == Key.Escape -> {
                            onCancel()
                            true
                        }

                        event.key == Key.Backspace || event.key == Key.Delete -> {
                            removeLast()
                            true
                        }

                        event.key == Key.Enter -> {
                            submitIfComplete(pin)
                            true
                        }

                        else -> {
                            val char = event.utf16CodePoint.toChar()
                            if (char in '0'..'9') {
                                addDigit(char.toString())
                                true
                            } else {
                                false
                            }
                        }
                    }
                }
                .padding(24.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(BgWhite)
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_close),
                        contentDescription = cancelText,
                        tint = TextPrimary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 430.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = effectiveTitle,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(Res.string.pin_keyboard_hint),
                        fontSize = 13.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (index in 0 until 4) {
                            val filled = index < pin.length
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(if (filled) TextSecondary else Color(0xFFD1D5DB))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .width(180.dp)
                            .height(2.dp)
                            .background(DividerNeutral)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    val message = when (error) {
                        PinError.INCORRECT -> incorrectText
                        PinError.LOCKED -> lockoutText
                        null -> if (isLockedOut()) lockoutText else ""
                    }
                    Text(
                        text = message,
                        color = ErrorRed,
                        fontSize = 14.sp
                    )

                    Spacer(modifier = Modifier.height(26.dp))

                    CompositionLocalProviderNumbers {
                        val rows = listOf(
                            listOf("1", "2", "3"),
                            listOf("4", "5", "6"),
                            listOf("7", "8", "9"),
                            listOf("CANCEL", "0", "BACKSPACE")
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rows.forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    row.forEach { key ->
                                        val isCancel = key == "CANCEL"
                                        val isBackspace = key == "BACKSPACE"
                                        KeypadButton(
                                            text = when {
                                                isCancel -> cancelText
                                                isBackspace -> ""
                                                else -> key
                                            },
                                            icon = if (isBackspace) {
                                                painterResource(Res.drawable.ic_backspace)
                                            } else {
                                                null
                                            },
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                focusRequester.requestFocus()
                                                when {
                                                    isCancel -> onCancel()
                                                    isBackspace -> removeLast()
                                                    else -> addDigit(key)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "OsraTube",
                modifier = Modifier.fillMaxWidth(),
                fontSize = 12.sp,
                color = TealPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CompositionLocalProviderNumbers(content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        content = content
    )
}
