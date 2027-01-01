package com.osratube.ui.screens.parent.childdetails.tabs

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.security.ProfilePinHasher
import com.osratube.ui.components.GenderSelector
import com.osratube.ui.screens.parent.childdetails.components.PillChip
import com.osratube.ui.screens.parent.childdetails.dialogs.CustomTimeLimitDialog
import com.osratube.ui.screens.parent.childdetails.dialogs.SetProfilePasswordDialog
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.DividerNeutral
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TimeSafetyTab(
    child: ChildProfile,
    channelDao: ChannelDao,
    sponsorBlockManager: SponsorBlockManager
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var showCustomLimitDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showRemovePasswordDialog by remember { mutableStateOf(false) }

    val limitActive = child.timeLimitEnabled && child.dailyLimitMinutes > 0
    val presetMinutes = listOf(30, 60, 120)
    val isCustomSelected = limitActive && child.dailyLimitMinutes !in presetMinutes

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SettingsCard {
                Text(
                    text = stringResource(id = R.string.gender_label),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                GenderSelector(
                    selected = child.gender,
                    onSelect = { gender ->
                        scope.launch(Dispatchers.IO) {
                            channelDao.updateGender(child.id, gender)
                        }
                    }
                )
            }
        }

        item {
            SettingsCard {
                Text(
                    text = stringResource(id = R.string.content_language_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.show_original_titles_label),
                        fontSize = 14.sp,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = child.showOriginalTitles,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                channelDao.updateShowOriginalTitles(child.id, enabled)
                            }
                        },
                        colors = tealSwitchColors()
                    )
                }

                Text(
                    text = stringResource(id = R.string.show_original_titles_caption),
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }
        }

        item {
            SettingsCard {
                Text(
                    text = stringResource(id = R.string.watch_time_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.daily_limit_label),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Switch(
                        checked = limitActive,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                if (enabled) {
                                    channelDao.updateTimeLimitEnabled(child.id, true)
                                    if (child.dailyLimitMinutes <= 0) {
                                        channelDao.updateDailyLimit(child.id, 60)
                                    }
                                } else {
                                    channelDao.updateTimeLimitEnabled(child.id, false)
                                }
                            }
                        },
                        colors = tealSwitchColors()
                    )
                }

                if (limitActive) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presetMinutes) { minutes ->
                            PillChip(
                                text = stringResource(
                                    id = when (minutes) {
                                        30 -> R.string.time_30_min
                                        60 -> R.string.time_1_hour
                                        else -> R.string.time_2_hours
                                    }
                                ),
                                selected = child.dailyLimitMinutes == minutes,
                                onClick = {
                                    scope.launch(Dispatchers.IO) {
                                        channelDao.updateDailyLimit(child.id, minutes)
                                    }
                                }
                            )
                        }
                        item {
                            PillChip(
                                text = stringResource(id = R.string.time_custom),
                                selected = isCustomSelected,
                                onClick = { showCustomLimitDialog = true }
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(id = R.string.watch_time_caption),
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }
        }

        item {
            SettingsCard {
                Text(
                    text = stringResource(id = R.string.search_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.allow_search_label),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Switch(
                        checked = child.searchEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                channelDao.updateSearchEnabled(child.id, enabled)
                            }
                        },
                        colors = tealSwitchColors()
                    )
                }

                Text(
                    text = stringResource(id = R.string.allow_search_caption),
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }
        }

        item {
            SettingsCard {
                Text(
                    text = stringResource(id = R.string.cast_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.allow_cast_label),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Switch(
                        checked = child.castEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch(Dispatchers.IO) {
                                channelDao.updateCastEnabled(child.id, enabled)
                            }
                        },
                        colors = tealSwitchColors()
                    )
                }

                Text(
                    text = stringResource(id = R.string.allow_cast_caption),
                    fontSize = 11.sp,
                    color = TextMuted
                )
            }
        }

        item {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(id = R.string.sponsorblock_title),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(id = R.string.sponsorblock_subtitle),
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }

                    var sponsorEnabled by remember { mutableStateOf(sponsorBlockManager.isEnabled) }
                    Switch(
                        checked = sponsorEnabled,
                        onCheckedChange = { enabled ->
                            sponsorEnabled = enabled
                            sponsorBlockManager.isEnabled = enabled
                        },
                        colors = tealSwitchColors()
                    )
                }
            }
        }

        item {
            SettingsCard {
                Text(
                    text = stringResource(id = R.string.profile_password_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.profile_password_label),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                    Switch(
                        checked = child.passwordEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showPasswordDialog = true
                            } else {
                                showRemovePasswordDialog = true
                            }
                        },
                        colors = tealSwitchColors()
                    )
                }

                if (child.passwordEnabled) {
                    HorizontalDivider(color = DividerNeutral)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPasswordDialog = true }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(id = R.string.change_password),
                            fontSize = 14.sp,
                            color = TextSecondary
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_down),
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.width(1.dp)) }
    }

    if (showCustomLimitDialog) {
        CustomTimeLimitDialog(
            currentMinutes = child.dailyLimitMinutes,
            onDismiss = { showCustomLimitDialog = false },
            onConfirm = { minutes ->
                showCustomLimitDialog = false
                scope.launch(Dispatchers.IO) {
                    channelDao.updateDailyLimit(child.id, minutes)
                    if (!child.timeLimitEnabled) {
                        channelDao.updateTimeLimitEnabled(child.id, true)
                    }
                }
            }
        )
    }

    if (showPasswordDialog) {
        SetProfilePasswordDialog(
            onDismiss = { showPasswordDialog = false },
            onConfirm = { pin ->
                showPasswordDialog = false
                val salt = ProfilePinHasher.generateSalt()
                val hash = ProfilePinHasher.hash(pin, salt)
                scope.launch(Dispatchers.IO) {
                    channelDao.updateProfilePassword(child.id, true, hash, salt)
                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            context,
                            context.getString(R.string.password_saved),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        )
    }

    if (showRemovePasswordDialog) {
        AlertDialog(
            onDismissRequest = { showRemovePasswordDialog = false },
            title = { Text(stringResource(id = R.string.dialog_remove_password_title)) },
            text = { Text(stringResource(id = R.string.dialog_remove_password_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRemovePasswordDialog = false
                        scope.launch(Dispatchers.IO) {
                            channelDao.updateProfilePassword(child.id, false, null, null)
                            withContext(Dispatchers.Main) {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.password_removed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text(stringResource(id = R.string.btn_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemovePasswordDialog = false }) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
private fun tealSwitchColors(): SwitchColors {
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = TealPrimary,
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = Color(0xFFD1D5DB),
        uncheckedBorderColor = Color.Transparent
    )
}
