package com.osratube.ui.screens.parent.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.core.util.LocaleHelper
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextPrimary

@Composable
fun LanguageSelectionDialog(
    onDismiss: () -> Unit
) {
    val currentLangCode = LocaleHelper.getCurrentLanguageCode()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(id = R.string.select_language_title),
                fontSize = 20.sp,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LocaleHelper.SUPPORTED_LANGUAGES.forEach { lang ->
                    val isSelected = lang.code == currentLangCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (lang.code != currentLangCode) {
                                    // التحديث الفوري التفاعلي بدون إغلاق التطبيق أو الخروج من وضع الأب
                                    LocaleHelper.setLocale(lang.code)
                                }
                                onDismiss()
                            }
                            .padding(vertical = 10.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = TealPrimary)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = lang.displayName,
                            fontSize = 17.sp,
                            color = TextPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(id = R.string.cancel))
            }
        },
        containerColor = BgWhite,
        shape = RoundedCornerShape(20.dp)
    )
}
