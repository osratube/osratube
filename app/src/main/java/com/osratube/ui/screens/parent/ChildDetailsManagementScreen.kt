package com.osratube.ui.screens.parent

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.osratube.core.model.ChannelTarget
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.AppDatabase
import com.osratube.data.local.ChannelDao
import com.osratube.data.local.getDatabase
import com.osratube.data.manager.ChildAvatarStore
import com.osratube.data.manager.SponsorBlockManager
import com.osratube.data.repository.ChannelIndexCoordinator
import com.osratube.extractor.NewPipeChannelIndexSource
import com.osratube.worker.ChannelIndexScheduler
import com.osratube.ui.screens.parent.childdetails.components.ChildDetailsTabs
import com.osratube.ui.screens.parent.childdetails.components.ChildDetailsTopBar
import com.osratube.ui.screens.parent.childdetails.components.ChildProfileHeader
import com.osratube.ui.screens.parent.childdetails.tabs.ApprovedChannelsTab
import com.osratube.ui.screens.parent.childdetails.tabs.BlockedVideosTab
import com.osratube.ui.screens.parent.childdetails.tabs.SearchAndAddTab
import com.osratube.ui.screens.parent.childdetails.tabs.TimeSafetyTab
import com.osratube.ui.theme.BgCream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ChildDetailsManagementScreen(
    child: ChildProfile,
    initialTab: Int = 0,
    channelDao: ChannelDao,
    sponsorBlockManager: SponsorBlockManager,
    onBack: () -> Unit,
    onExitParentMode: () -> Unit,
    onOpenChannel: (ChannelTarget) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val latestChild by channelDao.getProfileById(child.id).collectAsState(initial = child)
    val currentChild = latestChild ?: child

    val approvedChannels by channelDao
        .getChannelsForProfile(currentChild.id)
        .collectAsState(initial = emptyList())
    val blockedVideos by channelDao
        .getBlockedVideos(currentChild.id)
        .collectAsState(initial = emptyList())

    var selectedTab by rememberSaveable(currentChild.id, initialTab) {
        mutableIntStateOf(initialTab.coerceIn(0, 3))
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val path = ChildAvatarStore.saveAvatar(context, currentChild.id, uri, currentChild.avatarPath)
                if (path != null) {
                    channelDao.updateAvatarPath(currentChild.id, path)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgCream)
    ) {
        ChildDetailsTopBar(
            title = currentChild.name,
            onBack = onBack,
            onExit = onExitParentMode
        )

        ChildProfileHeader(
            profile = currentChild,
            approvedChannelsCount = approvedChannels.size,
            onAvatarClick = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )

        ChildDetailsTabs(
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )

        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                0 -> ApprovedChannelsTab(
                    channels = approvedChannels,
                    videoLibraryDao = AppDatabase.getDatabase(context).videoLibraryDao(),
                    onRemove = { channel ->
                        scope.launch(Dispatchers.IO) {
                            val database = AppDatabase.getDatabase(context)
                            val coordinator = ChannelIndexCoordinator(
                                indexSource = NewPipeChannelIndexSource,
                                videoLibraryDao = database.videoLibraryDao(),
                                channelDao = database.channelDao()
                            )
                            coordinator.unapproveChannel(currentChild.id, channel)
                            ChannelIndexScheduler.cancelChannelIndexing(context, channel.channelKey)
                        }
                    }
                )

                1 -> SearchAndAddTab(
                    child = currentChild,
                    approvedChannels = approvedChannels,
                    blockedVideos = blockedVideos,
                    channelDao = channelDao,
                    onOpenChannel = onOpenChannel
                )

                2 -> BlockedVideosTab(
                    blockedVideos = blockedVideos,
                    onUnblock = { video ->
                        scope.launch(Dispatchers.IO) {
                            channelDao.unblockVideo(video)
                        }
                    }
                )

                3 -> TimeSafetyTab(
                    child = currentChild,
                    channelDao = channelDao,
                    sponsorBlockManager = sponsorBlockManager
                )
            }
        }
    }
}
