package com.osratube.ui.screens.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.osratube.R
import com.osratube.core.model.toStreamInfoItem
import com.osratube.core.model.ChannelTarget
import com.osratube.core.navigation.ParentNavTab
import com.osratube.ui.search.PhoneParentSearchState
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.WatchHistoryDao
import com.osratube.data.manager.ChildAvatarStore
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.manager.TimeLimitManager
import com.osratube.data.security.PinManager
import com.osratube.ui.screens.channel.ChannelScreen
import com.osratube.ui.screens.channel.ChannelScreenMode
import com.osratube.ui.screens.parent.dialogs.AddChildDialog
import com.osratube.ui.screens.parent.dialogs.ChangePinDialog
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.CoralAccent
import com.osratube.ui.theme.TealLight
import com.osratube.ui.theme.TealPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.UUID

@Composable
fun ParentDashboardScreen(
    channelDao: ChannelDao,
    watchHistoryDao: WatchHistoryDao,
    pinManager: PinManager,
    sponsorBlockManager: SponsorBlockManager,
    timeLimitManager: TimeLimitManager,
    profiles: List<ChildProfile>,
    selectedTab: ParentNavTab,
    onSelectTab: (ParentNavTab) -> Unit,
    parentSearchState: PhoneParentSearchState,
    onSelectVideoToWatch: (StreamInfoItem, String) -> Unit,
    onExitParentMode: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedChildForDetails by remember { mutableStateOf<ChildProfile?>(null) }
    var selectedChildInitialTab by remember { mutableIntStateOf(0) }
    var isApproveChannelsOpen by remember { mutableStateOf(false) }
    var selectedChannelTarget by remember { mutableStateOf<ChannelTarget?>(null) }
    var selectedChannelChildId by remember { mutableStateOf<String?>(null) }
    val channelVideoListStates = remember { mutableMapOf<String, LazyListState>() }

    var showAddProfileDialog by remember { mutableStateOf(false) }
    var isAddingChild by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }

    BackHandler {
        if (selectedChannelTarget != null) {
            selectedChannelTarget = null
            selectedChannelChildId = null
        } else if (isApproveChannelsOpen) {
            isApproveChannelsOpen = false
        } else if (selectedChildForDetails != null) {
            selectedChildForDetails = null
        } else {
            showExitConfirmDialog = true
        }
    }

    Scaffold(
        containerColor = BgCream,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!isApproveChannelsOpen) {
                NavigationBar(
                    containerColor = BgWhite,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == ParentNavTab.HOME,
                        onClick = {
                            onSelectTab(ParentNavTab.HOME)
                            selectedChildForDetails = null
                            selectedChannelTarget = null
                            selectedChannelChildId = null
                        },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_home),
                                contentDescription = stringResource(id = R.string.nav_home),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(id = R.string.nav_home),
                                fontWeight = if (selectedTab == ParentNavTab.HOME) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = TealPrimary, indicatorColor = TealLight)
                    )

                    // 2. البحث: محرك بحث يوتيوب المفتوح للأب
                    NavigationBarItem(
                        selected = selectedTab == ParentNavTab.SEARCH,
                        onClick = {
                            onSelectTab(ParentNavTab.SEARCH)
                            selectedChildForDetails = null
                            selectedChannelTarget = null
                            selectedChannelChildId = null
                        },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_search),
                                contentDescription = stringResource(id = R.string.nav_search),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(id = R.string.nav_search),
                                fontWeight = if (selectedTab == ParentNavTab.SEARCH) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = TealPrimary, indicatorColor = TealLight)
                    )

                    // 3. الأطفال: قائمة الأطفال وإدارتهم (الصورة 1)
                    NavigationBarItem(
                        selected = selectedTab == ParentNavTab.CHILDREN,
                        onClick = {
                            onSelectTab(ParentNavTab.CHILDREN)
                            selectedChildForDetails = null
                            selectedChannelTarget = null
                            selectedChannelChildId = null
                        },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_children),
                                contentDescription = stringResource(id = R.string.nav_children),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(id = R.string.nav_children),
                                fontWeight = if (selectedTab == ParentNavTab.CHILDREN) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = TealPrimary, indicatorColor = TealLight)
                    )

                    // 4. الإعدادات العامة
                    NavigationBarItem(
                        selected = selectedTab == ParentNavTab.SETTINGS,
                        onClick = {
                            onSelectTab(ParentNavTab.SETTINGS)
                            selectedChildForDetails = null
                            selectedChannelTarget = null
                            selectedChannelChildId = null
                        },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_settings),
                                contentDescription = stringResource(id = R.string.nav_settings),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(id = R.string.nav_settings),
                                fontWeight = if (selectedTab == ParentNavTab.SETTINGS) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = TealPrimary, indicatorColor = TealLight)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val channelTarget = selectedChannelTarget
            if (channelTarget != null) {
                val channelListKey = "${channelTarget.channelKey ?: channelTarget.channelUrl}:${selectedChannelChildId.orEmpty()}"
                val channelVideoListState = remember(channelListKey) {
                    channelVideoListStates.getOrPut(channelListKey) { LazyListState() }
                }
                ChannelScreen(
                    target = channelTarget,
                    mode = ChannelScreenMode.Parent(
                        initialChildId = selectedChannelChildId
                    ),
                    videoListState = channelVideoListState,
                    onBack = {
                        selectedChannelTarget = null
                        selectedChannelChildId = null
                    },
                    onExitParentMode = { showExitConfirmDialog = true },
                    onPlayVideo = { video, url ->
                        onSelectVideoToWatch(video.toStreamInfoItem(), url)
                    }
                )
            } else if (isApproveChannelsOpen) {
                ApproveChannelsScreen(
                    profiles = profiles,
                    channelDao = channelDao,
                    onBack = { isApproveChannelsOpen = false },
                    onOpenChannel = { target, childId ->
                        selectedChannelChildId = childId
                        selectedChannelTarget = target
                    },
                    onExitParentMode = { showExitConfirmDialog = true }
                )
            } else if (selectedChildForDetails != null) {
                val selectedChild = profiles.firstOrNull { it.id == selectedChildForDetails?.id }
                    ?: selectedChildForDetails!!

                ChildDetailsManagementScreen(
                    child = selectedChild,
                    initialTab = selectedChildInitialTab,
                    channelDao = channelDao,
                    sponsorBlockManager = sponsorBlockManager,
                    onBack = { selectedChildForDetails = null },
                    onExitParentMode = { showExitConfirmDialog = true },
                    onOpenChannel = {
                        selectedChannelChildId = selectedChildForDetails?.id
                        selectedChannelTarget = it
                    }
                )
            } else {
                when (selectedTab) {
                    ParentNavTab.HOME -> {
                        ParentHomeTab(
                            profiles = profiles,
                            channelDao = channelDao,
                            watchHistoryDao = watchHistoryDao,
                            timeLimitManager = timeLimitManager,
                            snackbarHostState = snackbarHostState,
                            onOpenChild = { child, initialTab ->
                                selectedChildInitialTab = initialTab
                                selectedChildForDetails = child
                            },
                            onAddChild = { showAddProfileDialog = true },
                            onExitParentMode = { showExitConfirmDialog = true }
                        )
                    }

                    ParentNavTab.SEARCH -> {
                        DadSearchTab(
                            channelDao = channelDao,
                            searchState = parentSearchState,
                            onPlayVideo = { video, url ->
                                onSelectVideoToWatch(video, url)
                            },
                            onOpenChannel = {
                                selectedChannelChildId = null
                                selectedChannelTarget = it
                            },
                            onExitParentMode = { showExitConfirmDialog = true }
                        )
                    }

                    ParentNavTab.CHILDREN -> {
                        ChildrenManagementTab(
                            profiles = profiles,
                            channelDao = channelDao,
                            watchHistoryDao = watchHistoryDao,
                            onChildClick = { child ->
                                selectedChildInitialTab = 0
                                selectedChildForDetails = child
                            },
                            onAddChild = { showAddProfileDialog = true },
                            onOpenApproveChannels = { isApproveChannelsOpen = true },
                            onExitParentMode = { showExitConfirmDialog = true }
                        )
                    }

                    ParentNavTab.SETTINGS -> {
                        GeneralSettingsTab(
                            onChangePin = { showChangePinDialog = true },
                            onExitParentMode = { showExitConfirmDialog = true }
                        )
                    }
                }
            }
        }
    }

    // نافذة تأكيد الخروج من وضع الأب
    if (showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showExitConfirmDialog = false },
            title = { Text(stringResource(id = R.string.dialog_exit_parent_title)) },
            text = { Text(stringResource(id = R.string.dialog_exit_parent_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirmDialog = false
                        onExitParentMode()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAccent)
                ) {
                    Text(stringResource(id = R.string.dialog_exit_parent_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirmDialog = false }) {
                    Text(stringResource(id = R.string.cancel))
                }
            }
        )
    }

    if (showAddProfileDialog) {
        AddChildDialog(
            onDismiss = { showAddProfileDialog = false },
            isSaving = isAddingChild,
            onConfirm = { name, gender, avatarUri ->
                if (!isAddingChild) {
                    isAddingChild = true
                    scope.launch(Dispatchers.IO) {
                        val newId = UUID.randomUUID().toString()
                        val avatarPath = avatarUri?.let {
                            ChildAvatarStore.saveAvatar(context, newId, it)
                        }
                        val newProfile = ChildProfile(
                            id = newId,
                            name = name,
                            gender = gender,
                            avatarPath = avatarPath,
                            dailyLimitMinutes = 0
                        )
                        channelDao.insertProfile(newProfile)
                        withContext(Dispatchers.Main) {
                            isAddingChild = false
                            showAddProfileDialog = false
                        }
                    }
                }
            }
        )
    }

    if (showChangePinDialog) {
        ChangePinDialog(
            pinManager = pinManager,
            onDismiss = { showChangePinDialog = false }
        )
    }
}
