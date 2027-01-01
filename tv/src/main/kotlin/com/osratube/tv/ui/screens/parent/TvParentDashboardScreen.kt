package com.osratube.tv.ui.screens.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.osratube.core.update.AppUpdateStatus
import com.osratube.core.update.ExtractionHealthTracker
import com.osratube.core.update.InstallOutcome
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.WatchHistory
import com.osratube.data.local.AppDatabase
import com.osratube.data.security.ProfilePinHasher
import com.osratube.data.manager.DailyWatchSeconds
import com.osratube.tv.R
import com.osratube.tv.TvServices
import com.osratube.tv.core.TvLocaleManager
import com.osratube.tv.data.TvAppUpdateManager
import com.osratube.tv.data.TvAvatarPreset
import com.osratube.tv.data.TvAvatarPresets
import com.osratube.tv.data.TvVideoItem
import com.osratube.tv.data.toTvVideo
import com.osratube.tv.ui.components.RestoreTvDialogOpenerFocus
import com.osratube.tv.ui.components.TvAvatar
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.components.bringIntoViewOnFocus
import com.osratube.tv.ui.components.rememberTvDialogFocusRequester
import com.osratube.tv.ui.components.requestTvFocusWhenAvailable
import com.osratube.tv.ui.screens.player.TvPlayerScreen
import com.osratube.tv.ui.search.TvParentSearchState
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvRail
import com.osratube.tv.ui.theme.TvRailText
import com.osratube.tv.ui.theme.TvSurface
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

private enum class ParentTab(val labelRes: Int, val iconRes: Int) {
    Home(R.string.parent_tab_home, R.drawable.tv_nav_home),
    Search(R.string.dad_search_title, R.drawable.tv_nav_search),
    Children(R.string.parent_tab_children, R.drawable.tv_nav_parents),
    Settings(R.string.parent_tab_settings, R.drawable.ic_settings),
}

@Composable
fun TvParentDashboardScreen(
    services: TvServices,
    parentSearchState: TvParentSearchState,
    onChangePin: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onExit: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(ParentTab.Home) }
    var selectedChildForDetails by remember { mutableStateOf<ChildProfile?>(null) }
    var previewVideo by remember { mutableStateOf<TvVideoItem?>(null) }
    var isAddingChild by remember { mutableStateOf(false) }
    val addChildButtonFocusRequester = remember { FocusRequester() }
    val previewFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val childFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var previewReturnFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var selectedChildReturnFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var restorePreviewFocus by remember { mutableStateOf(false) }
    var restoreSelectedChildFocus by remember { mutableStateOf(false) }
    var restoreAddChildFocus by remember { mutableStateOf(false) }

    val profiles by services.channelDao.getAllProfiles().collectAsState(initial = emptyList())
    val allBlockedVideos by services.channelDao.getAllBlockedVideos().collectAsState(initial = emptyList())

    val todayStart = remember {
        LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }
    val todayHistory by services.database.watchHistoryDao()
        .observeRecentSince(todayStart, 50)
        .collectAsState(initial = emptyList())

    val homeTabFocusRequester = remember { FocusRequester() }
    val homeContentFocusRequester = remember { FocusRequester() }
    val searchContentFocusRequester = remember { FocusRequester() }
    val settingsContentFocusRequester = remember { FocusRequester() }
    var contentFocusRequest by remember { mutableIntStateOf(0) }

    BackHandler {
        when {
            isAddingChild -> {
                isAddingChild = false
                restoreAddChildFocus = true
            }
            previewVideo != null -> {
                previewVideo = null
                restorePreviewFocus = true
            }
            selectedChildForDetails != null -> {
                selectedChildForDetails = null
                restoreSelectedChildFocus = true
            }
            selectedTab != ParentTab.Home -> selectedTab = ParentTab.Home
            else -> onExit()
        }
    }

    LaunchedEffect(Unit) {
        runCatching { homeTabFocusRequester.requestFocus() }
    }

    LaunchedEffect(contentFocusRequest) {
        if (contentFocusRequest > 0) {
            val requester = when (selectedTab) {
                ParentTab.Home -> homeContentFocusRequester
                ParentTab.Search -> searchContentFocusRequester
                ParentTab.Children -> addChildButtonFocusRequester
                ParentTab.Settings -> settingsContentFocusRequester
            }
            requestTvFocusWhenAvailable(requester)
        }
    }

    LaunchedEffect(restoreAddChildFocus) {
        if (restoreAddChildFocus) {
            withFrameNanos { }
            runCatching { addChildButtonFocusRequester.requestFocus() }
            restoreAddChildFocus = false
        }
    }

    LaunchedEffect(restorePreviewFocus) {
        if (restorePreviewFocus) {
            requestFocusWhenAvailable(previewReturnFocusRequester)
            restorePreviewFocus = false
        }
    }

    LaunchedEffect(restoreSelectedChildFocus) {
        if (restoreSelectedChildFocus) {
            requestFocusWhenAvailable(selectedChildReturnFocusRequester)
            restoreSelectedChildFocus = false
        }
    }

    // Video Preview Mode
    val videoToPlay = previewVideo
    if (videoToPlay != null) {
        val previewProfile = ChildProfile(
            id = "parent_preview",
            name = "Parent",
            dailyLimitMinutes = 0,
            timeLimitEnabled = false,
        )
        TvPlayerScreen(
            video = videoToPlay,
            profile = previewProfile,
            services = services,
            onBack = {
                previewVideo = null
                restorePreviewFocus = true
            },
            modifier = Modifier.fillMaxSize(),
            isParentMode = true,
        )
        return
    }

    // Add Child Sub-Screen Mode
    if (isAddingChild) {
        TvChildProfileScreen(
            mode = TvChildProfileMode.Add,
            onCancel = {
                isAddingChild = false
                restoreAddChildFocus = true
            },
            onSave = { name, gender, avatarToken, pinHash, pinSalt ->
                scope.launch(Dispatchers.IO) {
                    val newProfile = ChildProfile(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        gender = gender,
                        avatarPath = avatarToken,
                        dailyLimitMinutes = 60,
                        timeLimitEnabled = true,
                        searchEnabled = true,
                        passwordEnabled = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank(),
                        pinHash = pinHash,
                        pinSalt = pinSalt,
                    )
                    services.channelDao.insertProfile(newProfile)
                }
                isAddingChild = false
                restoreAddChildFocus = true
            },
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    // Child Management Sub-Screen Mode
    val childToManage = selectedChildForDetails
    if (childToManage != null) {
        TvChildManagementScreen(
            child = childToManage,
            channelDao = services.channelDao,
            database = services.database,
            onBack = {
                selectedChildForDetails = null
                restoreSelectedChildFocus = true
            },
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(TvSurface),
    ) {
        // Start Sidebar / Rail
        ParentSidebar(
            selectedTab = selectedTab,
            onSelectTab = {
                selectedTab = it
                selectedChildForDetails = null
                contentFocusRequest++
            },
            onRequestContentFocus = { contentFocusRequest++ },
            onExit = onExit,
            homeFocusRequester = homeTabFocusRequester,
        )

        // Vertical divider
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(TvBorder),
        )

        // Main Content Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 32.dp, vertical = 24.dp),
        ) {
            when (selectedTab) {
                ParentTab.Home -> {
                    ParentHomeContent(
                        profiles = profiles,
                        todayHistory = todayHistory,
                        blockedVideos = allBlockedVideos,
                        services = services,
                        firstFocusRequester = homeContentFocusRequester,
                        previewFocusRequesterFor = { key ->
                            previewFocusRequesters.getOrPut(key) { FocusRequester() }
                        },
                        onPlayVideo = { video, focusRequester ->
                            previewReturnFocusRequester = focusRequester
                            previewVideo = video
                        },
                        onBlockVideo = { profileId, videoId, title, channelName ->
                            scope.launch(Dispatchers.IO) {
                                services.channelDao.blockVideo(
                                    BlockedVideo(
                                        profileId = profileId,
                                        videoId = videoId,
                                        videoTitle = title,
                                        channelName = channelName,
                                    )
                                )
                            }
                        },
                        onUnblockVideo = { profileId, videoId ->
                            scope.launch(Dispatchers.IO) {
                                services.channelDao.unblockVideoByKey(profileId, videoId)
                            }
                        },
                    )
                }

                ParentTab.Search -> {
                    TvDadSearchTab(
                        profiles = profiles,
                        channelDao = services.channelDao,
                        searchState = parentSearchState,
                        firstFocusRequester = searchContentFocusRequester,
                        previewFocusRequesterFor = { key ->
                            previewFocusRequesters.getOrPut(key) { FocusRequester() }
                        },
                        onPlayVideo = { video, focusRequester ->
                            previewReturnFocusRequester = focusRequester
                            previewVideo = video
                        },
                    )
                }

                ParentTab.Children -> {
                    ParentChildrenTabContent(
                        profiles = profiles,
                        services = services,
                        firstFocusRequester = addChildButtonFocusRequester,
                        childFocusRequesterFor = { id ->
                            childFocusRequesters.getOrPut(id) { FocusRequester() }
                        },
                        onSelectChild = { child, focusRequester ->
                            selectedChildReturnFocusRequester = focusRequester
                            selectedChildForDetails = child
                        },
                        onAddChild = { isAddingChild = true },
                    )
                }

                ParentTab.Settings -> {
                    ParentSettingsContent(
                        services = services,
                        firstFocusRequester = settingsContentFocusRequester,
                        onChangePin = onChangePin,
                        onSelectLanguage = onSelectLanguage,
                        onExit = onExit,
                    )
                }
            }
        }
    }
}

@Composable
private fun ParentSidebar(
    selectedTab: ParentTab,
    onSelectTab: (ParentTab) -> Unit,
    onRequestContentFocus: () -> Unit,
    onExit: () -> Unit,
    homeFocusRequester: FocusRequester,
) {
    Column(
        modifier = Modifier
            .width(TvRail.Width)
            .fillMaxHeight()
            .background(TvSurface)
            .padding(vertical = 24.dp, horizontal = TvRail.ItemInset)
            .onPreviewKeyEvent { event ->
                if (
                    event.type == KeyEventType.KeyDown &&
                    (event.key == Key.DirectionLeft || event.key == Key.DirectionRight)
                ) {
                    onRequestContentFocus()
                    true
                } else {
                    false
                }
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = TvPrimary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Text(
            text = stringResource(R.string.parent_dashboard_title),
            style = MaterialTheme.typography.bodySmall,
            color = TvTextSecondary,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(Modifier.height(16.dp))

        ParentTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()
            val pillShape = RoundedCornerShape(TvRail.PillRadius)
            val contentColor = if (isFocused) TvTextPrimary else TvRailText

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TvRail.ItemHeight)
                    .clip(pillShape)
                    .then(
                        if (isFocused) {
                            Modifier
                                .background(TvPrimary.copy(alpha = 0.25f))
                                .border(TvRail.RingWidth, TvFocusCoral, pillShape)
                        } else if (isSelected) {
                            Modifier.background(TvSurfaceRaised)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (tab == ParentTab.Home) Modifier.focusRequester(homeFocusRequester) else Modifier
                    )
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelectTab(tab) },
                    )
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        painter = painterResource(tab.iconRes),
                        contentDescription = stringResource(tab.labelRes),
                        tint = contentColor,
                        modifier = Modifier.size(TvRail.IconSize),
                    )
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor,
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Exit button
        val exitInteractionSource = remember { MutableInteractionSource() }
        val exitFocused by exitInteractionSource.collectIsFocusedAsState()
        val pillShape = RoundedCornerShape(TvRail.PillRadius)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(TvRail.ItemHeight)
                .clip(pillShape)
                .then(
                    if (exitFocused) {
                        Modifier
                            .background(TvFocusCoral.copy(alpha = 0.25f))
                            .border(TvRail.RingWidth, TvFocusCoral, pillShape)
                    } else {
                        Modifier
                    }
                )
                .clickable(
                    interactionSource = exitInteractionSource,
                    indication = null,
                    onClick = onExit,
                )
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.parent_exit),
                    tint = if (exitFocused) TvFocusCoral else TvTextSecondary,
                    modifier = Modifier.size(TvRail.IconSize),
                )
                Text(
                    text = stringResource(R.string.parent_exit),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (exitFocused) TvFocusCoral else TvTextSecondary,
                )
            }
        }
    }
}

@Composable
private fun ParentHomeContent(
    profiles: List<ChildProfile>,
    todayHistory: List<WatchHistory>,
    blockedVideos: List<BlockedVideo>,
    services: TvServices,
    firstFocusRequester: FocusRequester,
    previewFocusRequesterFor: (String) -> FocusRequester,
    onPlayVideo: (TvVideoItem, FocusRequester) -> Unit,
    onBlockVideo: (profileId: String, videoId: String, title: String, channelName: String) -> Unit,
    onUnblockVideo: (profileId: String, videoId: String) -> Unit,
) {
    var statsTab by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember(context) { TvAppUpdateManager.get(context) }
    val hasExtractionFailure by ExtractionHealthTracker.hasExtractionFailure.collectAsState()
    var updateStatus by remember { mutableStateOf<AppUpdateStatus>(AppUpdateStatus.Idle) }
    var isDownloadingUpdate by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableIntStateOf(0) }
    var updateMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(hasExtractionFailure) {
        val result = updateManager.checkForUpdate(force = hasExtractionFailure)
        if (result !is AppUpdateStatus.Idle) {
            updateStatus = result
        }
    }

    val blockedKeys = remember(blockedVideos) {
        blockedVideos.map { "${it.profileId}:${it.videoId}" }.toSet()
    }
    val profilesById = remember(profiles) { profiles.associateBy { it.id } }
    val availableUpdate = updateStatus as? AppUpdateStatus.Available
    val hasFocusableTopBanner = (availableUpdate != null && !isDownloadingUpdate) ||
        (availableUpdate == null && hasExtractionFailure)
    val firstHistoryEntry = todayHistory.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        if (availableUpdate != null) {
            item(key = "tv_app_update_banner") {
                val isArabic = Locale.getDefault().language == "ar"
                val notes = if (isArabic) {
                    availableUpdate.info.notesAr.ifBlank { availableUpdate.info.notesEn }
                } else {
                    availableUpdate.info.notesEn.ifBlank { availableUpdate.info.notesAr }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(TvSurfaceRaised)
                        .border(
                            width = 1.5.dp,
                            color = if (availableUpdate.isUrgent) TvFocusCoral else TvPrimary,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                        Text(
                            text = if (availableUpdate.isUrgent) {
                                stringResource(R.string.update_urgent_title, availableUpdate.info.latestVersionName)
                            } else {
                                stringResource(R.string.update_available_title, availableUpdate.info.latestVersionName)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (availableUpdate.isUrgent) TvFocusCoral else TvPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (notes.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextSecondary,
                            )
                        }
                        if (updateMessage != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = updateMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvFocusCoral,
                            )
                        }
                    }
                    if (isDownloadingUpdate) {
                        Text(
                            text = stringResource(R.string.update_downloading_pct, downloadProgress),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextPrimary,
                        )
                    } else {
                        val isCached = remember(availableUpdate.info, isDownloadingUpdate) {
                            updateManager.isApkCached(availableUpdate.info)
                        }
                        TvPrimaryButton(
                            onClick = {
                                isDownloadingUpdate = true
                                downloadProgress = 0
                                updateMessage = null
                                scope.launch {
                                    val res = updateManager.downloadAndInstall(availableUpdate.info) { pct ->
                                        downloadProgress = pct
                                    }
                                    isDownloadingUpdate = false
                                    res.onSuccess { outcome ->
                                        if (outcome == InstallOutcome.PERMISSION_REQUIRED) {
                                            updateMessage = context.getString(R.string.update_permission_required)
                                        }
                                    }.onFailure { err ->
                                        updateMessage = context.getString(
                                            R.string.update_failed,
                                            err.localizedMessage ?: "Error"
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.focusRequester(firstFocusRequester),
                        ) {
                            Text(
                                text = stringResource(
                                    if (isCached) R.string.update_install_ready_btn else R.string.update_now_btn
                                )
                            )
                        }
                    }
                }
            }
        } else if (hasExtractionFailure) {
            item(key = "tv_extraction_warning_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(TvSurfaceRaised)
                        .border(1.5.dp, TvFocusCoral, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                        Text(
                            text = stringResource(R.string.update_extraction_warning_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TvFocusCoral,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.update_extraction_warning_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvTextSecondary,
                        )
                        if (updateMessage != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = updateMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = TvTextPrimary,
                            )
                        }
                    }
                    TvSecondaryButton(
                        onClick = {
                            scope.launch {
                                val result = updateManager.checkForUpdate(force = true)
                                updateStatus = result
                                updateMessage = when (result) {
                                    is AppUpdateStatus.UpToDate -> context.getString(R.string.update_up_to_date)
                                    is AppUpdateStatus.Error -> context.getString(R.string.update_failed, result.message)
                                    else -> null
                                }
                            }
                        },
                        modifier = Modifier.focusRequester(firstFocusRequester),
                    ) {
                        Text(text = stringResource(R.string.update_check_btn))
                    }
                }
            }
        }

        // Summary Cards Row
        item(key = "summary_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SummaryCard(
                    title = stringResource(R.string.parent_summary_children),
                    count = profiles.size.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    title = stringResource(R.string.parent_summary_blocked),
                    count = blockedVideos.size.toString(),
                    modifier = Modifier.weight(1f),
                )
                SummaryCard(
                    title = stringResource(R.string.parent_summary_history),
                    count = todayHistory.size.toString(),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Stats Section with Today / Week Switcher
        item(key = "stats_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.parent_today_watched, ""),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(TvSurfaceRaised)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        stringResource(R.string.parent_tab_today) to 0,
                        stringResource(R.string.parent_tab_week) to 1,
                    ).forEach { (label, index) ->
                        val active = statsTab == index
                        val interactionSource = remember { MutableInteractionSource() }
                        val focused by interactionSource.collectIsFocusedAsState()

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) TvPrimary else Color.Transparent)
                                .then(
                                    if (focused) Modifier.border(2.dp, TvFocusCoral, RoundedCornerShape(16.dp)) else Modifier
                                )
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { statsTab = index },
                                )
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (active || focused) TvTextPrimary else TvTextSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Child Time Cards (Today vs Week)
        if (statsTab == 0) {
            items(profiles, key = { "today_${it.id}" }) { profile ->
                val watchedSeconds = remember(profile.id) {
                    services.timeLimitManager.getWatchedSecondsToday(profile.id)
                }
                ChildTodayTimeCard(profile = profile, watchedSeconds = watchedSeconds)
            }
        } else {
            items(profiles, key = { "week_${it.id}" }) { profile ->
                val days = remember(profile.id) {
                    services.timeLimitManager.getLast7Days(profile.id)
                }
                ChildWeekTimeCard(profile = profile, days = days)
            }
        }

        // Review Today's Activity Section
        item(key = "review_header") {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.parent_review_title),
                style = MaterialTheme.typography.titleLarge,
                color = TvTextPrimary,
                fontWeight = FontWeight.Bold,
            )
        }

        if (todayHistory.isEmpty()) {
            item(key = "empty_history") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(TvSurfaceRaised)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.parent_no_history),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                    )
                }
            }
        } else {
            items(todayHistory, key = { "${it.profileId}:${it.videoId}" }) { entry ->
                val child = profilesById[entry.profileId]
                val key = "${entry.profileId}:${entry.videoId}"
                val isBlocked = key in blockedKeys
                val playFocusRequester = if (!hasFocusableTopBanner && entry == firstHistoryEntry) {
                    firstFocusRequester
                } else {
                    previewFocusRequesterFor("home:$key")
                }

                RecentWatchRowItem(
                    entry = entry,
                    childName = child?.name ?: "",
                    isBlocked = isBlocked,
                    playFocusRequester = playFocusRequester,
                    onPlay = { onPlayVideo(entry.toTvVideo(), playFocusRequester) },
                    onToggleBlock = {
                        if (isBlocked) {
                            onUnblockVideo(entry.profileId, entry.videoId)
                        } else {
                            onBlockVideo(entry.profileId, entry.videoId, entry.title, entry.channelName)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun ParentChildrenTabContent(
    profiles: List<ChildProfile>,
    services: TvServices,
    firstFocusRequester: FocusRequester,
    childFocusRequesterFor: (String) -> FocusRequester,
    onSelectChild: (ChildProfile, FocusRequester) -> Unit,
    onAddChild: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
    ) {
        item(key = "children_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.parent_summary_children),
                    style = MaterialTheme.typography.displaySmall,
                    color = TvTextPrimary,
                    fontWeight = FontWeight.Bold,
                )

                TvPrimaryButton(
                    onClick = onAddChild,
                    modifier = Modifier.focusRequester(firstFocusRequester),
                ) {
                    Text(text = stringResource(R.string.btn_add_child))
                }
            }
        }

        items(profiles, key = { it.id }) { child ->
            val childApprovedChannels by services.channelDao.getChannelsForProfile(child.id).collectAsState(initial = emptyList())
            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()
            val shape = RoundedCornerShape(16.dp)
            val childFocusRequester = childFocusRequesterFor(child.id)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(TvSurfaceRaised)
                    .border(if (isFocused) 2.dp else 1.dp, if (isFocused) TvFocusCoral else TvBorder, shape)
                    .focusRequester(childFocusRequester)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onSelectChild(child, childFocusRequester) },
                    )
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        TvAvatar(
                            preset = TvAvatarPresets.fromToken(child.avatarPath),
                            fallbackText = child.name,
                            modifier = Modifier.size(54.dp),
                        )
                        Column {
                            Text(
                                text = child.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = TvTextPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.parent_summary_channels) + ": ${childApprovedChannels.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvTextSecondary,
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        val limitInfo = if (child.timeLimitEnabled && child.dailyLimitMinutes > 0) {
                            stringResource(R.string.minutes_format, child.dailyLimitMinutes)
                        } else {
                            stringResource(R.string.time_unlimited)
                        }
                        Text(
                            text = limitInfo,
                            style = MaterialTheme.typography.titleMedium,
                            color = TvPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (child.searchEnabled) stringResource(R.string.parent_enabled) else stringResource(R.string.parent_disabled),
                            style = MaterialTheme.typography.bodySmall,
                            color = TvTextSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    count: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(TvSurfaceRaised)
            .border(1.dp, TvBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TvTextSecondary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = count,
                style = MaterialTheme.typography.displaySmall,
                color = TvTextPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ChildTodayTimeCard(
    profile: ChildProfile,
    watchedSeconds: Long,
) {
    val watchedMinutes = (watchedSeconds / 60).toInt()
    val limitActive = profile.timeLimitEnabled && profile.dailyLimitMinutes > 0
    val limitReached = limitActive && watchedMinutes >= profile.dailyLimitMinutes
    val progress = if (limitActive) {
        (watchedSeconds.toFloat() / (profile.dailyLimitMinutes * 60f)).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(TvSurfaceRaised)
            .border(1.dp, if (limitReached) TvFocusCoral else TvBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TvAvatar(
                preset = TvAvatarPresets.fromToken(profile.avatarPath),
                fallbackText = profile.name,
                modifier = Modifier.size(52.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    if (limitActive) {
                        Text(
                            text = stringResource(R.string.parent_percentage, (progress * 100).toInt()),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (limitReached) TvFocusCoral else TvPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = if (limitActive) {
                        stringResource(
                            R.string.parent_time_of_limit,
                            formatMinutes(watchedMinutes),
                            formatMinutes(profile.dailyLimitMinutes),
                        )
                    } else {
                        stringResource(R.string.parent_watched_unlimited, formatMinutes(watchedMinutes))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary,
                )

                Spacer(Modifier.height(8.dp))

                if (limitActive) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = if (limitReached) TvFocusCoral else TvPrimary,
                        trackColor = TvSurfaceFocused,
                    )
                    if (limitReached) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.parent_limit_reached),
                            style = MaterialTheme.typography.bodySmall,
                            color = TvFocusCoral,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildWeekTimeCard(
    profile: ChildProfile,
    days: List<DailyWatchSeconds>,
) {
    val totalSeconds = days.sumOf { it.seconds }
    val averageSeconds = totalSeconds / 7
    val maxSeconds = days.maxOfOrNull { it.seconds }?.coerceAtLeast(1L) ?: 1L

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(TvSurfaceRaised)
            .border(1.dp, TvBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TvAvatar(
                    preset = TvAvatarPresets.fromToken(profile.avatarPath),
                    fallbackText = profile.name,
                    modifier = Modifier.size(48.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TvTextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.parent_week_total, formatMinutes((totalSeconds / 60).toInt())),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvTextSecondary,
                    )
                }
                Text(
                    text = stringResource(R.string.parent_week_average, formatMinutes((averageSeconds / 60).toInt())),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary,
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                days.forEach { day ->
                    val fraction = (day.seconds.toFloat() / maxSeconds).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.5f)
                                .height((fraction * 40f).dp.coerceAtLeast(4.dp))
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (day.seconds > 0) TvPrimary else TvBorder),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            style = MaterialTheme.typography.bodySmall,
                            color = TvTextSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentWatchRowItem(
    entry: WatchHistory,
    childName: String,
    isBlocked: Boolean,
    playFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onToggleBlock: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    val thumbnail = entry.thumbnailUrl.ifBlank {
        "https://i.ytimg.com/vi/${entry.videoId}/hqdefault.jpg"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TvSurfaceRaised)
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) TvFocusCoral else TvBorder, shape)
            .padding(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AsyncImage(
                model = thumbnail,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(100.dp)
                    .height(58.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(TvSurface),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TvTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (childName.isNotBlank()) {
                        Text(
                            text = childName,
                            style = MaterialTheme.typography.bodySmall,
                            color = TvPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = entry.channelName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TvTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            TvPrimaryButton(
                onClick = onPlay,
                modifier = Modifier.focusRequester(playFocusRequester),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_play),
                    contentDescription = stringResource(R.string.parent_play_video),
                    modifier = Modifier.size(20.dp),
                )
            }

            TvSecondaryButton(onClick = onToggleBlock) {
                Text(
                    text = stringResource(if (isBlocked) R.string.parent_unblock_video else R.string.parent_block_video),
                    color = if (isBlocked) TvTextSecondary else TvFocusCoral,
                )
            }
        }
    }
}



@Composable
private fun ParentSettingsContent(
    services: TvServices,
    firstFocusRequester: FocusRequester,
    onChangePin: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onExit: () -> Unit,
) {
    var showQualityDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var currentQuality by remember {
        mutableStateOf(services.settingsStore.getString("default_quality", "720") ?: "720")
    }
    val qualityFocusRequester = remember { FocusRequester() }
    var restoreQualityFocus by remember { mutableStateOf(false) }
    RestoreTvDialogOpenerFocus(restoreQualityFocus, qualityFocusRequester) {
        restoreQualityFocus = false
    }
    val languageFocusRequester = remember { FocusRequester() }
    var restoreLanguageFocus by remember { mutableStateOf(false) }
    RestoreTvDialogOpenerFocus(restoreLanguageFocus, languageFocusRequester) {
        restoreLanguageFocus = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.parent_tab_settings),
            style = MaterialTheme.typography.displaySmall,
            color = TvTextPrimary,
            fontWeight = FontWeight.Bold,
        )

        SettingsActionCard(
            title = stringResource(R.string.parent_change_pin),
            subtitle = stringResource(R.string.parent_pin_subtitle),
            actionText = stringResource(R.string.btn_change),
            onClick = onChangePin,
            modifier = Modifier.focusRequester(firstFocusRequester),
        )

        // Default Video Quality Setting
        val qualityDisplay = when (currentQuality) {
            "auto" -> stringResource(R.string.quality_auto)
            else -> "${currentQuality}p"
        }
        SettingsActionCard(
            title = stringResource(R.string.default_quality_title),
            subtitle = qualityDisplay,
            actionText = stringResource(R.string.btn_change),
            onClick = { showQualityDialog = true },
            modifier = Modifier.focusRequester(qualityFocusRequester),
        )

        val currentLang = services.localeManager.currentCode()
        val langDisplay = TvLocaleManager.languages
            .firstOrNull { it.code == currentLang }?.displayName
            ?: currentLang
        SettingsActionCard(
            title = stringResource(R.string.parent_switch_language),
            subtitle = langDisplay,
            actionText = stringResource(R.string.btn_change),
            onClick = { showLanguageDialog = true },
            modifier = Modifier.focusRequester(languageFocusRequester),
        )

        SettingsActionCard(
            title = stringResource(R.string.parent_exit),
            subtitle = stringResource(R.string.back_to_profiles),
            actionText = stringResource(R.string.btn_exit),
            onClick = onExit,
        )
    }

    if (showQualityDialog) {
        val qualityOptions = listOf("auto", "1080", "720", "480", "360")
        val selectedQuality = if (currentQuality in qualityOptions) currentQuality else qualityOptions.first()
        val initialFocusRequester = rememberTvDialogFocusRequester()
        AlertDialog(
            onDismissRequest = {
                showQualityDialog = false
                restoreQualityFocus = true
            },
            title = {
                Text(
                    text = stringResource(R.string.default_quality_title),
                    color = TvTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qualityOptions) { q ->
                        val isSelected = q == currentQuality
                        val label = if (q == "auto") stringResource(R.string.quality_auto) else "${q}p"
                        TvSecondaryButton(
                            onClick = {
                                services.settingsStore.putString("default_quality", q)
                                currentQuality = q
                                showQualityDialog = false
                                restoreQualityFocus = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (q == selectedQuality) {
                                        Modifier.focusRequester(initialFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) TvPrimary else TvTextPrimary,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                if (isSelected) {
                                    Text("✓", color = TvPrimary, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TvSecondaryButton(
                    onClick = {
                        showQualityDialog = false
                        restoreQualityFocus = true
                    },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            containerColor = TvSurfaceRaised,
        )
    }

    if (showLanguageDialog) {
        val currentLanguage = services.localeManager.currentCode()
        val selectedLanguage = if (TvLocaleManager.languages.any { it.code == currentLanguage }) {
            currentLanguage
        } else {
            TvLocaleManager.languages.first().code
        }
        val initialFocusRequester = rememberTvDialogFocusRequester()
        AlertDialog(
            onDismissRequest = {
                showLanguageDialog = false
                restoreLanguageFocus = true
            },
            title = {
                Text(
                    text = stringResource(R.string.parent_switch_language),
                    color = TvTextPrimary,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TvLocaleManager.languages, key = { it.code }) { language ->
                        TvSecondaryButton(
                            onClick = {
                                showLanguageDialog = false
                                if (language.code == currentLanguage) {
                                    restoreLanguageFocus = true
                                } else {
                                    onSelectLanguage(language.code)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (language.code == selectedLanguage) {
                                        Modifier.focusRequester(initialFocusRequester)
                                    } else {
                                        Modifier
                                    }
                                ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = language.displayName,
                                    color = if (language.code == selectedLanguage) TvPrimary else TvTextPrimary,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                if (language.code == selectedLanguage) {
                                    Text("✓", color = TvPrimary, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TvSecondaryButton(
                    onClick = {
                        showLanguageDialog = false
                        restoreLanguageFocus = true
                    },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            containerColor = TvSurfaceRaised,
        )
    }
}

@Composable
private fun SettingsActionCard(
    title: String,
    subtitle: String,
    actionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TvSurfaceRaised)
            .border(if (isFocused) 2.dp else 1.dp, if (isFocused) TvFocusCoral else TvBorder, shape)
            .bringIntoViewOnFocus()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TvTextPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary,
                )
            }
            TvPrimaryButton(onClick = onClick) {
                Text(text = actionText)
            }
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return if (hours > 0) {
        "${hours}h ${mins}m"
    } else {
        "${mins}m"
    }
}

private suspend fun requestFocusWhenAvailable(requester: FocusRequester?) {
    if (requester == null) return
    for (i in 0..5) {
        withFrameNanos { }
        val ok = runCatching {
            requester.requestFocus()
            true
        }.getOrDefault(false)
        if (ok) break
    }
}
