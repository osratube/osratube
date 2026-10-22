package com.osratube.ui.screens.parent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ChildrenManagementTab(
    profiles: List<ChildProfile>,
    channelDao: ChannelDao,
    onChildClick: (ChildProfile) -> Unit,
    onAddChild: () -> Unit,
    onOpenApproveChannels: () -> Unit,
    onExitParentMode: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ringColors = listOf(RingPink, RingBlue, RingGreen, RingOrange)

    var childToDelete by remember { mutableStateOf<ChildProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.children_tab_title),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            ParentExitButton(onClick = onExitParentMode)
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            itemsIndexed(profiles) { index, profile ->
                val ringColor = ringColors[index % ringColors.size]
                val channels by channelDao.getChannelsForProfile(profile.id).collectAsState(initial = emptyList())

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(95.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = BgWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // صورة البروفايل
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .border(3.dp, ringColor, CircleShape)
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(ringColor.copy(alpha = 0.15f))
                                .clickable { onChildClick(profile) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_child),
                                contentDescription = profile.name,
                                tint = ringColor,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        // الاسم وعدد القنوات
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onChildClick(profile) }
                        ) {
                            Text(
                                text = profile.name,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(id = R.string.approved_channels_count, channels.size),
                                fontSize = 13.sp,
                                color = TextMuted
                            )
                        }

                        // زر التعديل (القلم)
                        IconButton(onClick = { onChildClick(profile) }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_edit),
                                contentDescription = stringResource(id = R.string.save),
                                tint = TextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        // زر الحذف (سلة المهملات الحمراء - مطابق للصورة 1)
                        IconButton(onClick = { childToDelete = profile }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_delete),
                                contentDescription = stringResource(id = R.string.btn_delete),
                                tint = ErrorRed,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // زر إضافة طفل
        Button(
            onClick = onAddChild,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
        ) {
            Text(
                text = stringResource(id = R.string.btn_add_child),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = TextWhite
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // زر اعتماد القنوات
        OutlinedButton(
            onClick = onOpenApproveChannels,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = profiles.isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, TealPrimary),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TealPrimary)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_search),
                contentDescription = null,
                tint = TealPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.btn_approve_channels),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    // نافذة تأكيد حذف الطفل
    if (childToDelete != null) {
        val target = childToDelete!!
        AlertDialog(
            onDismissRequest = { childToDelete = null },
            title = { Text(stringResource(id = R.string.dialog_delete_child_title)) },
            text = { Text(stringResource(id = R.string.dialog_delete_child_message, target.name)) },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            channelDao.deleteChannelsForProfile(target.id)
                            channelDao.deleteProfile(target)
                        }
                        childToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text(stringResource(id = R.string.btn_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { childToDelete = null }) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        )
    }
}
