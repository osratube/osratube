package com.osratube.ui.screens.parent.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.data.entity.ChildGender
import com.osratube.ui.components.ChildAvatarPreview
import com.osratube.ui.components.GenderSelector
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.RingBlue
import com.osratube.ui.theme.TealPrimary

@Composable
fun AddChildDialog(
    onDismiss: () -> Unit,
    isSaving: Boolean = false,
    onConfirm: (String, ChildGender, Uri?) -> Unit
) {
    var profileName by remember { mutableStateOf("") }
    var selectedGender by remember { mutableStateOf<ChildGender?>(null) }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) avatarUri = uri
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text(stringResource(id = R.string.dialog_add_child_title)) },
        text = {
            val avatarPreview = avatarUri
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (avatarPreview != null) {
                        AsyncImage(
                            model = avatarPreview,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .border(3.dp, RingBlue, CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        ChildAvatarPreview(
                            avatarPath = null,
                            gender = selectedGender,
                            seed = profileName,
                            size = 76.dp
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isSaving
                        ) {
                            Text(stringResource(id = R.string.choose_photo))
                        }
                        if (avatarUri != null) {
                            TextButton(
                                onClick = { avatarUri = null },
                                enabled = !isSaving
                            ) {
                                Text(stringResource(id = R.string.remove_photo))
                            }
                        }
                    }
                }

                TextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    placeholder = { Text(stringResource(id = R.string.child_name_placeholder)) },
                    singleLine = true,
                    enabled = !isSaving,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = stringResource(id = R.string.gender_label),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextMuted
                )

                GenderSelector(
                    selected = selectedGender,
                    onSelect = { selectedGender = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val gender = selectedGender
                    if (profileName.isNotBlank() && gender != null) {
                        onConfirm(profileName.trim(), gender, avatarUri)
                    }
                },
                enabled = profileName.isNotBlank() && selectedGender != null && !isSaving,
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
