package com.osratube.ui.screens.parent.dialogs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.osratube.R
import com.osratube.ui.theme.TealPrimary

@Composable
fun AddChildDialog(
    onDismiss: () -> Unit,
    isSaving: Boolean = false,
    onConfirm: (String) -> Unit
) {
    var profileName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(id = R.string.dialog_add_child_title)) },
        text = {
            TextField(
                value = profileName,
                onValueChange = { profileName = it },
                placeholder = { Text(stringResource(id = R.string.child_name_placeholder)) },
                singleLine = true,
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (profileName.isNotBlank()) {
                        onConfirm(profileName.trim())
                    }
                },
                enabled = profileName.isNotBlank() && !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
            ) {
                Text(stringResource(id = R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(id = R.string.cancel))
            }
        }
    )
}
