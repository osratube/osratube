package com.osratube.ui.screens.parent.dialogs

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.osratube.R
import com.osratube.data.security.PinManager
import com.osratube.ui.theme.TealPrimary

@Composable
fun ChangePinDialog(
    pinManager: PinManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var newPin by remember { mutableStateOf("") }
    val successToast = stringResource(id = R.string.toast_pin_changed)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(id = R.string.change_pin_title)) },
        text = {
            TextField(
                value = newPin,
                onValueChange = { input ->
                    // تحديد الطول بدقة على 4 أرقام فقط
                    if (input.length <= 4 && input.all { it.isDigit() }) {
                        newPin = input
                    }
                },
                placeholder = { Text("•••• (4 أرقام)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length == 4) {
                        pinManager.setPin(newPin)
                        Toast.makeText(context, successToast, Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                },
                enabled = newPin.length == 4, // الزر لا يُفعل إلا عند إدخال 4 أرقام بالضبط
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
            ) {
                Text(stringResource(id = R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.cancel))
            }
        }
    )
}
