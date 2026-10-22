package com.osratube.ui.screens.parent.childdetails.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextWhite
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height

@Composable
fun SetProfilePasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }

    val isValid = pin.length == 4 && pin == confirmation

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(id = R.string.set_password_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { value ->
                        if (value.length <= 4 && value.all { it.isDigit() }) pin = value
                    },
                    label = { Text(stringResource(id = R.string.password_hint)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )

                Spacer(modifier = androidx.compose.ui.Modifier.height(10.dp))

                OutlinedTextField(
                    value = confirmation,
                    onValueChange = { value ->
                        if (value.length <= 4 && value.all { it.isDigit() }) confirmation = value
                    },
                    label = { Text(stringResource(id = R.string.confirm_password_hint)) },
                    singleLine = true,
                    isError = confirmation.isNotBlank() && confirmation != pin,
                    supportingText = {
                        when {
                            confirmation.isNotBlank() && confirmation != pin ->
                                Text(stringResource(id = R.string.password_mismatch))
                            pin.isNotBlank() && pin.length < 4 ->
                                Text(stringResource(id = R.string.password_invalid_length))
                            else -> Unit
                        }
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isValid) onConfirm(pin) },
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
