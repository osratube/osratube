package com.osratube.ui.screens.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.core.model.ChannelTarget
import com.osratube.core.navigation.ParentNavTab
import com.osratube.core.util.extractVideoId
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.security.PinManager
import com.osratube.extractor.YouTubeExtractorHelper
import com.osratube.ui.components.rememberOriginalVideoTitle
import com.osratube.ui.screens.channel.ChannelScreen
import com.osratube.ui.screens.channel.ChannelScreenMode
import com.osratube.ui.screens.parent.dialogs.AddChildDialog
import com.osratube.ui.screens.parent.dialogs.ChangePinDialog
import com.osratube.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.UUID

@Composable
fun ParentDashboardScreen(
    channelDao: ChannelDao,
    pinManager: PinManager,
    sponsorBlockManager: SponsorBlockManager,
    profiles: List<ChildProfile>,
    onSelectVideoToWatch: (StreamInfoItem, String) -> Unit,
    onExitParentMode: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(ParentNavTab.HOME) }
    var selectedChildForDetails by remember { mutableStateOf<ChildProfile?>(null) }
    var isApproveChannelsOpen by remember { mutableStateOf(false) }
    var selectedChannelTarget by remember { mutableStateOf<ChannelTarget?>(null) }
    var selectedChannelChildId by remember { mutableStateOf<String?>(null) }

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
        bottomBar = {
            if (!isApproveChannelsOpen) {
                NavigationBar(
                    containerColor = BgWhite,
                    tonalElevation = 8.dp
                ) {
                    // 1. الرئيسية: استكشاف يوتيوب الحر للأب
                    NavigationBarItem(
                        selected = selectedTab == ParentNavTab.HOME,
                        onClick = {
                            selectedTab = ParentNavTab.HOME
                            selectedChildForDetails = null
                            selectedChannelTarget = null
                            selectedChannelChildId = null
                        },
                        icon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_play),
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
                            selectedTab = ParentNavTab.SEARCH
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
                            selectedTab = ParentNavTab.CHILDREN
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
                            selectedTab = ParentNavTab.SETTINGS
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
                ChannelScreen(
                    target = channelTarget,
                    mode = ChannelScreenMode.Parent(
                        initialChildId = selectedChannelChildId
                    ),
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
                        DadExploreFeed(
                            onVideoClick = { video, url ->
                                onSelectVideoToWatch(video, url)
                            },
                            onExitParentMode = { showExitConfirmDialog = true }
                        )
                    }

                    ParentNavTab.SEARCH -> {
                        DadSearchTab(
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
                            onChildClick = { child -> selectedChildForDetails = child },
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
            onConfirm = { name ->
                if (!isAddingChild) {
                    isAddingChild = true
                    scope.launch(Dispatchers.IO) {
                        val newProfile = ChildProfile(
                            id = UUID.randomUUID().toString(),
                            name = name,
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

// شاشة استكشاف يوتيوب المفتوحة للأب
@Composable
fun DadExploreFeed(
    onVideoClick: (StreamInfoItem, String) -> Unit,
    onExitParentMode: () -> Unit
) {
    var videos by remember { mutableStateOf<List<StreamInfoItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val sampleChannels = listOf(
                    "https://www.youtube.com/@TEDEd",
                    "https://www.youtube.com/@NASA",
                    "https://www.youtube.com/@Veritasium"
                )
                val all = mutableListOf<StreamInfoItem>()
                for (url in sampleChannels) {
                    all.addAll(YouTubeExtractorHelper.loadChannelVideos(url).take(6))
                }
                withContext(Dispatchers.Main) {
                    videos = all.shuffled()
                    isLoading = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { isLoading = false }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.dad_feed_title),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            ParentExitButton(onClick = onExitParentMode)
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TealPrimary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(videos) { _, video ->
                    val videoId = remember(video.url) { extractVideoId(video.url) }
                    val displayTitle = rememberOriginalVideoTitle(videoId, video.name)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onVideoClick(video, video.url) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = BgWhite),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 10f)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                val fallbackUrl = if (videoId.isNotBlank()) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else null
                                val imageUrl = video.thumbnails.maxByOrNull { it.width }?.url ?: fallbackUrl

                                AsyncImage(
                                    model = imageUrl,
                                    contentDescription = displayTitle,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = displayTitle,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 2,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
