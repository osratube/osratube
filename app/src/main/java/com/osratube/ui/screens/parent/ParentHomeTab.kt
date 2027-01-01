package com.osratube.ui.screens.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.update.InstallOutcome
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.WatchHistoryDao
import com.osratube.data.manager.DailyWatchSeconds
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.update.AppUpdateManager
import com.osratube.ui.components.ChildAvatar
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.BorderNeutral
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.RingPink
import com.osratube.ui.theme.TealLight
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary
import com.osratube.ui.theme.TextWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ParentHomeTab(
    profiles: List<ChildProfile>,
    channelDao: ChannelDao,
    watchHistoryDao: WatchHistoryDao,
    timeLimitManager: TimeLimitManager,
    snackbarHostState: SnackbarHostState,
    onOpenChild: (ChildProfile, Int) -> Unit,
    onAddChild: () -> Unit,
    onExitParentMode: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val updateManager = remember(context) { AppUpdateManager.get(context) }
    val hasExtractionFailure by ExtractionHealthTracker.hasExtractionFailure.collectAsState()
    var updateStatus by remember { mutableStateOf<AppUpdateStatus>(AppUpdateStatus.Idle) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }

    LaunchedEffect(hasExtractionFailure) {
        val result = updateManager.checkForUpdate(force = hasExtractionFailure)
        if (result !is AppUpdateStatus.Idle) {
            updateStatus = result
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(30_000)
            refreshTick++
        }
    }

    val todayStart = remember(refreshTick) {
        LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
    val history by watchHistoryDao
        .observeRecentSince(todayStart, 50)
        .collectAsState(initial = emptyList())
    val blockedVideos by channelDao
        .getAllBlockedVideos()
        .collectAsState(initial = emptyList())
    val blockedKeys = remember(blockedVideos) {
        blockedVideos.map { "${it.profileId}:${it.videoId}" }.toSet()
    }
    val profilesById = remember(profiles) { profiles.associateBy { it.id } }
    val visibleHistory = remember(history, profilesById) {
        history.filter { profilesById.containsKey(it.profileId) }
    }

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
            Column {
                Text(
                    text = stringResource(id = R.string.nav_home),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(id = R.string.parent_home_subtitle),
                    fontSize = 13.sp,
                    color = TextMuted
                )
            }
            ParentExitButton(onClick = onExitParentMode)
        }

        Spacer(modifier = Modifier.height(16.dp))

        StatsTabSwitcher(
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                val availableUpdate = updateStatus as? AppUpdateStatus.Available
                if (availableUpdate != null) {
                    item(key = "app_update_banner") {
                        val isArabic = Locale.getDefault().language == "ar"
                        val notes = if (isArabic) {
                            availableUpdate.info.notesAr.ifBlank { availableUpdate.info.notesEn }
                        } else {
                            availableUpdate.info.notesEn.ifBlank { availableUpdate.info.notesAr }
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (availableUpdate.isUrgent) Color(0xFFFFEDE8) else TealLight
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (availableUpdate.isUrgent) {
                                        stringResource(id = R.string.update_urgent_title, availableUpdate.info.latestVersionName)
                                    } else {
                                        stringResource(id = R.string.update_available_title, availableUpdate.info.latestVersionName)
                                    },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (availableUpdate.isUrgent) ErrorRed else TealPrimary
                                )
                                if (notes.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = notes,
                                        fontSize = 13.sp,
                                        color = TextSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                if (isDownloadingUpdate) {
                                    LinearProgressIndicator(
                                        progress = { downloadProgress / 100f },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(id = R.string.update_downloading_pct, downloadProgress),
                                        fontSize = 12.sp,
                                        color = TextMuted
                                    )
                                } else {
                                    val isCached = remember(availableUpdate.info, isDownloadingUpdate) {
                                        updateManager.isApkCached(availableUpdate.info)
                                    }
                                    Button(
                                        onClick = {
                                            isDownloadingUpdate = true
                                            downloadProgress = 0
                                            scope.launch {
                                                val res = updateManager.downloadAndInstall(availableUpdate.info) { pct ->
                                                    downloadProgress = pct
                                                }
                                                isDownloadingUpdate = false
                                                res.onSuccess { outcome ->
                                                    if (outcome == InstallOutcome.PERMISSION_REQUIRED) {
                                                        snackbarHostState.showSnackbar(
                                                            context.getString(R.string.update_permission_required)
                                                        )
                                                    }
                                                }.onFailure { err ->
                                                    snackbarHostState.showSnackbar(
                                                        context.getString(
                                                            R.string.update_failed,
                                                            err.localizedMessage ?: "Error"
                                                        )
                                                    )
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (availableUpdate.isUrgent) ErrorRed else BlueButton
                                        )
                                    ) {
                                        Text(
                                            text = stringResource(
                                                id = if (isCached) R.string.update_install_ready_btn else R.string.update_now_btn
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (hasExtractionFailure) {
                    item(key = "extraction_warning_banner") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEDE8)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = stringResource(id = R.string.update_extraction_warning_title),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ErrorRed
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(id = R.string.update_extraction_warning_desc),
                                    fontSize = 13.sp,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            val result = updateManager.checkForUpdate(force = true)
                                            updateStatus = result
                                            if (result is AppUpdateStatus.UpToDate) {
                                                snackbarHostState.showSnackbar(context.getString(R.string.update_up_to_date))
                                            } else if (result is AppUpdateStatus.Error) {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.update_failed, result.message)
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.update_check_btn),
                                        color = ErrorRed,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    SectionTitle(stringResource(id = R.string.parent_today_title))
                }

                if (profiles.isEmpty()) {
                    item {
                        EmptyStateCard(
                            message = stringResource(id = R.string.parent_no_children),
                            actionLabel = stringResource(id = R.string.btn_add_child),
                            onAction = onAddChild
                        )
                    }
                } else {
                    items(profiles, key = { it.id }) { profile ->
                        val watchedSeconds = remember(profile.id, refreshTick) {
                            timeLimitManager.getWatchedSecondsToday(profile.id)
                        }
                        ChildTimeCard(
                            profile = profile,
                            watchedSeconds = watchedSeconds,
                            onClick = { onOpenChild(profile, 3) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    SectionTitle(stringResource(id = R.string.parent_review_title))
                }

                if (visibleHistory.isEmpty()) {
                    item {
                        EmptyStateCard(
                            message = stringResource(id = R.string.parent_no_watch_today)
                        )
                    }
                } else {
                    items(
                        items = visibleHistory,
                        key = { "${it.profileId}:${it.videoId}" }
                    ) { entry ->
                        val child = profilesById[entry.profileId]
                        val key = "${entry.profileId}:${entry.videoId}"
                        RecentWatchRow(
                            entry = entry,
                            child = child,
                            isBlocked = key in blockedKeys,
                            onBlock = {
                                val profileId = entry.profileId
                                val videoId = entry.videoId
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        channelDao.blockVideo(
                                            BlockedVideo(
                                                profileId = profileId,
                                                videoId = videoId,
                                                videoTitle = entry.title,
                                                channelName = entry.channelName
                                            )
                                        )
                                    }
                                    val result = snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            R.string.toast_video_blocked,
                                            child?.name.orEmpty()
                                        ),
                                        actionLabel = context.getString(R.string.parent_undo)
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        withContext(Dispatchers.IO) {
                                            channelDao.unblockVideoByKey(profileId, videoId)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 18.dp)
            ) {
                item {
                    SectionTitle(stringResource(id = R.string.parent_week_title))
                }

                if (profiles.isEmpty()) {
                    item {
                        EmptyStateCard(
                            message = stringResource(id = R.string.parent_no_children),
                            actionLabel = stringResource(id = R.string.btn_add_child),
                            onAction = onAddChild
                        )
                    }
                } else {
                    items(profiles, key = { it.id }) { profile ->
                        val days = remember(profile.id, refreshTick) {
                            timeLimitManager.getLast7Days(profile.id)
                        }
                        WeekChildCard(profile = profile, days = days)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsTabSwitcher(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(BgWhite)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            stringResource(id = R.string.parent_tab_today),
            stringResource(id = R.string.parent_tab_week)
        ).forEachIndexed { index, label ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selectedIndex == index) TealPrimary else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedIndex == index) TextWhite else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun ChildTimeCard(
    profile: ChildProfile,
    watchedSeconds: Long,
    onClick: () -> Unit
) {
    val watchedMinutes = (watchedSeconds / 60).toInt()
    val limitActive = profile.timeLimitEnabled && profile.dailyLimitMinutes > 0
    val limitReached = limitActive && watchedMinutes >= profile.dailyLimitMinutes
    val progress = if (limitActive) {
        (watchedSeconds.toFloat() / (profile.dailyLimitMinutes * 60f)).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChildAvatar(profile = profile, size = 56.dp)

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (limitActive) {
                        Text(
                            text = stringResource(id = R.string.parent_percentage, (progress * 100).toInt()),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (limitReached) ErrorRed else TealPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = if (limitActive) {
                        stringResource(
                            id = R.string.parent_time_of_limit,
                            formatMinutes(watchedMinutes),
                            formatMinutes(profile.dailyLimitMinutes)
                        )
                    } else {
                        stringResource(
                            id = R.string.parent_watched_unlimited,
                            formatMinutes(watchedMinutes)
                        )
                    },
                    fontSize = 13.sp,
                    color = TextMuted
                )

                Spacer(modifier = Modifier.height(7.dp))

                if (limitActive) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = if (limitReached) ErrorRed else TealPrimary,
                        trackColor = TealLight
                    )
                    if (limitReached) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = stringResource(id = R.string.parent_limit_reached),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ErrorRed
                        )
                    }
                } else {
                    Text(
                        text = stringResource(id = R.string.time_unlimited),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BlueButton
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekChildCard(
    profile: ChildProfile,
    days: List<DailyWatchSeconds>
) {
    val totalSeconds = days.sumOf { it.seconds }
    val averageSeconds = totalSeconds / 7
    val maxSeconds = days.maxOfOrNull { it.seconds }?.coerceAtLeast(1L) ?: 1L
    val accent = if (profile.gender == com.osratube.data.entity.ChildGender.GIRL) RingPink else TealPrimary

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChildAvatar(profile = profile, size = 50.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(
                            id = R.string.parent_week_total,
                            formatMinutes((totalSeconds / 60).toInt())
                        ),
                        fontSize = 12.sp,
                        color = TextMuted
                    )
                }
                Text(
                    text = stringResource(
                        id = R.string.parent_week_average,
                        formatMinutes((averageSeconds / 60).toInt())
                    ),
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEach { day ->
                    val fraction = (day.seconds.toFloat() / maxSeconds).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height((fraction * 44f).dp.coerceAtLeast(4.dp))
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (day.seconds > 0) accent else BorderNeutral)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = day.date.dayOfWeek.getDisplayName(
                                TextStyle.SHORT,
                                Locale.getDefault()
                            ),
                            fontSize = 9.sp,
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentWatchRow(
    entry: WatchHistory,
    child: ChildProfile?,
    isBlocked: Boolean,
    onBlock: () -> Unit
) {
    val title = rememberOriginalVideoTitle(entry.videoId, entry.title)
    val thumbnail = entry.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/${entry.videoId}/hqdefault.jpg"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(88.dp)
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(BgCream)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = child?.name.orEmpty(),
                    fontSize = 11.sp,
                    color = TextMuted,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isBlocked) {
                Text(
                    text = stringResource(id = R.string.parent_blocked),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(BgCream)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                )
            } else {
                TextButton(
                    onClick = onBlock,
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorRed)
                ) {
                    Text(
                        text = stringResource(id = R.string.parent_block),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = message,
                fontSize = 13.sp,
                color = TextMuted,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun formatMinutes(totalMinutes: Int): String {
    return if (totalMinutes >= 60) {
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        if (minutes == 0) {
            stringResource(id = R.string.parent_hours_value, hours)
        } else {
            stringResource(id = R.string.parent_hours_minutes_value, hours, minutes)
        }
    } else {
        stringResource(id = R.string.parent_minutes_value, totalMinutes)
    }
}
