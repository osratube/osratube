package com.osratube.ui.screens.parent.childdetails.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextWhite

@Composable
fun CustomTimeLimitDialog(
    currentMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var minutesText by remember {
        mutableStateOf(if (currentMinutes > 0) currentMinutes.toString() else "")
    }

    val minutes = minutesText.toIntOrNull()
    val isValid = minutes != null && minutes in 1..1440

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(id = R.string.custom_limit_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { value ->
                        if (value.length <= 4 && value.all { it.isDigit() }) {
                            minutesText = value
                        }
                    },
                    placeholder = { Text(stringResource(id = R.string.custom_limit_hint)) },
                    singleLine = true,
                    isError = minutesText.isNotBlank() && !isValid,
                    supportingText = {
                        if (minutesText.isNotBlank() && !isValid) {
                            Text(stringResource(id = R.string.custom_limit_invalid))
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isValid) onConfirm(minutes!!) },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
            ) {
                Text(text = stringResource(id = R.string.save), color = TextWhite, fontSize = 14.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.cancel))
            }
        }
    )
}
