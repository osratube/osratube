package com.osratube.sharedui.screens.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.theme.ErrorRed
import org.jetbrains.compose.resources.stringResource

@Composable
fun ChangeParentPinDialog(
    title: String,
    requireCurrentPin: Boolean,
    verifyCurrentPin: (String) -> Boolean,
    onSavePin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val mismatchText = stringResource(Res.string.pin_mismatch)
    val lengthText = stringResource(Res.string.pin_length_error)
    val incorrectText = stringResource(Res.string.pin_incorrect)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (requireCurrentPin) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { input ->
                            currentPin = input.filter { it.isDigit() }.take(4)
                            error = null
                        },
                        label = { Text(stringResource(Res.string.current_pin_label)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { input ->
                        newPin = input.filter { it.isDigit() }.take(4)
                        error = null
                    },
                    label = { Text(stringResource(Res.string.new_pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { input ->
                        confirmPin = input.filter { it.isDigit() }.take(4)
                        error = null
                    },
                    label = { Text(stringResource(Res.string.confirm_pin_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(text = error.orEmpty(), color = ErrorRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length != 4 || confirmPin.length != 4) {
                        error = lengthText
                        return@Button
                    }
                    if (requireCurrentPin && !verifyCurrentPin(currentPin)) {
                        error = incorrectText
                        return@Button
                    }
                    if (newPin != confirmPin) {
                        error = mismatchText
                        return@Button
                    }
                    onSavePin(newPin)
                    onDismiss()
                },
                enabled = newPin.length == 4 && confirmPin.length == 4 &&
                    (!requireCurrentPin || currentPin.length == 4)
            ) {
                Text(stringResource(Res.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cancel))
            }
        }
    )
}
