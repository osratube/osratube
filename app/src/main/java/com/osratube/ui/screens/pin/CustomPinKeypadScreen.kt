package com.osratube.ui.screens.pin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.security.PinManager
import com.osratube.ui.components.KeypadButton
import com.osratube.ui.theme.*

@Composable
fun CustomPinKeypadScreen(
    onCancel: () -> Unit,
    onSuccess: () -> Unit,
    pinManager: PinManager? = null,
    title: String? = null,
    onVerifyPin: ((String) -> Boolean)? = null,
    isLockedOut: (() -> Boolean)? = null
) {
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val cancelText = stringResource(id = R.string.cancel)
    val incorrectPinText = stringResource(id = R.string.pin_incorrect)
    val lockoutText = stringResource(id = R.string.pin_lockout)
    val effectiveTitle = title ?: stringResource(id = R.string.enter_pin_title)
    val verifyPin: (String) -> Boolean = onVerifyPin ?: { pinManager?.verifyPin(it) ?: false }
    val lockedOut: () -> Boolean = isLockedOut ?: { pinManager?.isLockedOut() ?: false }

    BackHandler { onCancel() }

    Scaffold(containerColor = BgCream) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                IconButton(onClick = onCancel) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = cancelText,
                        tint = TextPrimary
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = effectiveTitle,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Spacer(modifier = Modifier.height(32.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until 4) {
                        val isFilled = i < pin.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (isFilled) TextSecondary else Color(0xFFD1D5DB))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(2.dp)
                        .background(DividerNeutral)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = errorMessage ?: if (lockedOut()) lockoutText else "",
                    color = ErrorRed,
                    fontSize = 14.sp
                )
            }

            // تثبيت اتجاه الأرقام دائماً على LTR مهما كانت لغة التطبيق
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val buttonRows = listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9"),
                        listOf("CANCEL", "0", "BACKSPACE")
                    )

                    for (row in buttonRows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            for (key in row) {
                                val isBackspace = key == "BACKSPACE"
                                val isCancel = key == "CANCEL"
                                val buttonDisplayText = when {
                                    isCancel -> cancelText
                                    isBackspace -> ""
                                    else -> key
                                }

                                KeypadButton(
                                    text = buttonDisplayText,
                                    icon = if (isBackspace) painterResource(id = R.drawable.ic_backspace) else null,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        if (lockedOut()) return@KeypadButton

                                        when (key) {
                                            "CANCEL" -> onCancel()
                                            "BACKSPACE" -> {
                                                if (pin.isNotEmpty()) {
                                                    pin = pin.dropLast(1)
                                                    errorMessage = null
                                                }
                                            }
                                            else -> handleDigit(
                                                digit = key,
                                                currentPin = pin,
                                                verifyPin = verifyPin,
                                                onSuccess = onSuccess,
                                                updatePin = { pin = it },
                                                updateError = { errorMessage = it },
                                                errorText = incorrectPinText
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private fun handleDigit(
    digit: String,
    currentPin: String,
    verifyPin: (String) -> Boolean,
    onSuccess: () -> Unit,
    updatePin: (String) -> Unit,
    updateError: (String?) -> Unit,
    errorText: String
) {
    if (currentPin.length < 4) {
        val newPin = currentPin + digit
        updatePin(newPin)
        updateError(null)

        if (newPin.length == 4) {
            if (verifyPin(newPin)) {
                onSuccess()
            } else {
                updateError(errorText)
                updatePin("")
            }
        }
    }
}