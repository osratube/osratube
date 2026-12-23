package com.osratube.ui.screens.parent

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.core.extractor.SearchResults
import com.osratube.core.model.ChannelTarget
import com.osratube.core.model.toChannelTarget
import com.osratube.core.util.resolveChannelKey
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.extractor.NewPipeVideoExtractor
import com.osratube.worker.ChannelIndexScheduler
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ApproveChannelsScreen(
    profiles: List<ChildProfile>,
    channelDao: ChannelDao,
    onBack: () -> Unit,
    onOpenChannel: (ChannelTarget, String?) -> Unit,
    onExitParentMode: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var selectedChildId by remember { mutableStateOf(profiles.firstOrNull()?.id ?: "") }
    val currentTargetChild = remember(profiles, selectedChildId) {
        profiles.find { it.id == selectedChildId } ?: profiles.firstOrNull()
    }

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf(SearchResults(emptyList(), emptyList())) }
    var isSearching by remember { mutableStateOf(false) }

    val approvedChannels by channelDao.getChannelsForProfile(currentTargetChild?.id ?: "").collectAsState(initial = emptyList())

    val channelsList = remember(searchResults) { searchResults.channels }
    val videosList = remember(searchResults) { searchResults.videos }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
            .padding(16.dp)
    ) {
        // العنوان وزر الرجوع
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_close),
                    contentDescription = stringResource(id = R.string.back),
                    tint = TextPrimary
                )
            }
            Text(
                text = stringResource(id = R.string.title_approve_channels),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            ParentExitButton(onClick = onExitParentMode)
        }

        Spacer(modifier = Modifier.height(14.dp))

        // شريط البحث (الصورة 2)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(stringResource(id = R.string.search_placeholder_channels_videos)) },
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = null,
                    tint = TextMuted
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    Text(
                        text = stringResource(id = R.string.search_btn),
                        color = TealPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable {
                                isSearching = true
                                scope.launch(Dispatchers.IO) {
                                    try {
                                        val results = NewPipeVideoExtractor.search(searchQuery.trim())
                                        withContext(Dispatchers.Main) {
                                            searchResults = results
                                            isSearching = false
                                        }
                                    } catch (e: Exception) {
                                        Log.e("OsraTube", "Search failed", e)
                                        withContext(Dispatchers.Main) { isSearching = false }
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp)
                    )
                }
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        // محدد الطفل (Approve for:) (الصورة 2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(id = R.string.approve_for_prefix),
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.width(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(profiles) { profile ->
                    val isCur = profile.id == currentTargetChild?.id
                    FilterChip(
                        selected = isCur,
                        onClick = { selectedChildId = profile.id },
                        label = { Text(profile.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TealPrimary,
                            selectedLabelColor = TextWhite
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(modifier = Modifier.weight(1f)) {
            if (isSearching) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = TealPrimary)
                }
            } else if (searchResults.channels.isEmpty() && searchResults.videos.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (searchQuery.isBlank())
                            stringResource(id = R.string.search_empty_hint)
                        else
                            stringResource(id = R.string.search_no_results),
                        color = TextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // قسم القنوات (Channels)
                    if (channelsList.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(id = R.string.section_channels),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        items(channelsList) { item ->
                            val isApproved = approvedChannels.any {
                                it.channelUrl.contains(item.channelUrl) || it.channelName == item.name
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BgWhite, RoundedCornerShape(16.dp))
                                    .clickable {
                                        onOpenChannel(item.toChannelTarget(), currentTargetChild?.id)
                                    }
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(TealSubtle),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_child),
                                            contentDescription = null,
                                            tint = TealPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(item.name, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1)
                                        Text(
                                            text = stringResource(id = R.string.subscribers_count, item.subscriberCount.toString()),
                                            fontSize = 12.sp,
                                            color = TextMuted
                                        )
                                    }
                                }

                                if (isApproved) {
                                    Button(
                                        onClick = {},
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = TealLight)
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.btn_approved),
                                            color = TealPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            val target = currentTargetChild ?: return@Button
                                            scope.launch(Dispatchers.IO) {
                                                val channelKey = resolveChannelKey(
                                                    channelId = item.channelUrl,
                                                    channelUrl = item.channelUrl
                                                )
                                                channelDao.insertChannel(
                                                    AllowedChannel(
                                                        profileId = target.id,
                                                        channelId = item.channelUrl,
                                                        channelName = item.name,
                                                        channelUrl = item.channelUrl,
                                                        thumbnailUrl = item.thumbnailUrl,
                                                        channelKey = channelKey
                                                    )
                                                )
                                                ChannelIndexScheduler.enqueueInitialSync(context, channelKey, item.channelUrl)
                                                withContext(Dispatchers.Main) {
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.toast_channel_approved, item.name, target.name),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                                    ) {
                                        Text(
                                            text = stringResource(id = R.string.btn_add_short),
                                            color = TextWhite
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // قسم الفيديوهات (Videos)
                    if (videosList.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(id = R.string.section_videos),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        items(videosList) { item ->
                            val videoId = item.videoId
                            val displayTitle = rememberOriginalVideoTitle(videoId, item.title)
                            val fallbackUrl = if (videoId.isNotBlank()) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else null
                            val thumbUrl = item.thumbnailUrl.ifBlank { fallbackUrl }
                            var showMenu by remember { mutableStateOf(false) }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BgWhite, RoundedCornerShape(16.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(115.dp)
                                        .height(72.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    AsyncImage(
                                        model = thumbUrl,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )

                                    val minutes = item.durationSeconds / 60
                                    val seconds = item.durationSeconds % 60
                                    val durFormatted = String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color.Black.copy(alpha = 0.75f))
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(durFormatted, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayTitle,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        maxLines = 2,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.channelName,
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                }

                                // زر النقاط الثلاث مع القائمة المنبثقة
                                Box {
                                    IconButton(onClick = { showMenu = true }) {
                                        Text("⋮", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                                    }
                                    DropdownMenu(
                                        expanded = showMenu,
                                        onDismissRequest = { showMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_child),
                                                        contentDescription = null,
                                                        tint = TealPrimary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = stringResource(id = R.string.btn_approve_channel),
                                                        color = TealPrimary
                                                    )
                                                }
                                            },
                                            onClick = {
                                                showMenu = false
                                                val target = currentTargetChild ?: return@DropdownMenuItem
                                                scope.launch(Dispatchers.IO) {
                                                    val channelKey = resolveChannelKey(
                                                        channelId = item.channelUrl,
                                                        channelUrl = item.channelUrl
                                                    )
                                                    channelDao.insertChannel(
                                                        AllowedChannel(
                                                            profileId = target.id,
                                                            channelId = item.channelUrl,
                                                            channelName = item.channelName,
                                                            channelUrl = item.channelUrl,
                                                            thumbnailUrl = item.channelAvatarUrl.ifBlank { item.thumbnailUrl },
                                                            channelKey = channelKey
                                                        )
                                                    )
                                                    ChannelIndexScheduler.enqueueInitialSync(context, channelKey, item.channelUrl)
                                                    withContext(Dispatchers.Main) {
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(R.string.toast_channel_approved, item.channelName, target.name),
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        painter = painterResource(id = R.drawable.ic_close),
                                                        contentDescription = null,
                                                        tint = ErrorRed,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = stringResource(id = R.string.btn_block_this_video),
                                                        color = ErrorRed
                                                    )
                                                }
                                            },
                                            onClick = {
                                                showMenu = false
                                                val target = currentTargetChild ?: return@DropdownMenuItem
                                                scope.launch(Dispatchers.IO) {
                                                    channelDao.blockVideo(
                                                        BlockedVideo(
                                                            profileId = target.id,
                                                            videoId = videoId,
                                                            videoTitle = displayTitle,
                                                            channelName = item.channelName
                                                        )
                                                    )
                                                    withContext(Dispatchers.Main) {
                                                        Toast.makeText(
                                                            context,
                                                            context.getString(R.string.toast_video_blocked, target.name),
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
