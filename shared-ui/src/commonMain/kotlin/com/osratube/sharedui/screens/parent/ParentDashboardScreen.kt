package com.osratube.sharedui.screens.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import com.osratube.core.extractor.VideoExtractor
import com.osratube.core.model.ChannelTarget
import com.osratube.core.navigation.ParentNavTab
import com.osratube.data.repository.ChannelScreenRepository
import com.osratube.data.entity.AllowedChannel
import com.osratube.data.entity.BlockedVideo
import com.osratube.data.entity.ChannelIndexState
import com.osratube.data.entity.ChildProfile
import com.osratube.data.entity.WatchHistory
import com.osratube.sharedui.components.NetworkImage
import com.osratube.sharedui.components.ProfileAvatar
import com.osratube.sharedui.layout.LocalOsraWindowSizeClass
import com.osratube.sharedui.layout.OsraWindowSizeClass
import com.osratube.sharedui.resources.*
import com.osratube.sharedui.screens.channel.ChannelScreen
import com.osratube.sharedui.screens.player.PlayableVideo
import com.osratube.sharedui.theme.AppLanguage
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.BorderNeutral
import com.osratube.sharedui.theme.ErrorRed
import com.osratube.sharedui.theme.PastelBlue
import com.osratube.sharedui.theme.PastelLavender
import com.osratube.sharedui.theme.PastelMint
import com.osratube.sharedui.theme.PastelYellow
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TealSubtle
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

data class ParentDashboardData(
    val profiles: List<ChildProfile>,
    val channelsCounts: Map<String, Int>,
    val channelsByProfile: Map<String, List<AllowedChannel>>,
    val watchedSecondsToday: Map<String, Long>,
    val history: List<WatchHistory>,
    val blockedVideos: List<BlockedVideo>,
    val channelIndexStates: Map<String, ChannelIndexState> = emptyMap()
)

private data class ParentNavItem(
    val tab: ParentNavTab,
    val label: StringResource,
    val icon: DrawableResource
)

private data class SummarySpec(
    val icon: DrawableResource,
    val label: String,
    val value: Int,
    val color: Color
)

private val parentNavItems = listOf(
    ParentNavItem(ParentNavTab.HOME, Res.string.nav_home, Res.drawable.ic_home),
    ParentNavItem(ParentNavTab.CHILDREN, Res.string.nav_children, Res.drawable.ic_children),
    ParentNavItem(ParentNavTab.SEARCH, Res.string.nav_search, Res.drawable.ic_search),
    ParentNavItem(ParentNavTab.SETTINGS, Res.string.nav_settings, Res.drawable.ic_settings)
)

@Composable
fun ParentDashboardScreen(
    data: ParentDashboardData,
    language: AppLanguage,
    actions: ChildManagementActions,
    extractor: VideoExtractor,
    channelRepository: ChannelScreenRepository,
    onPlayVideo: (PlayableVideo) -> Unit,
    verifyParentPin: (String) -> Boolean,
    onChangeParentPin: (String) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onExitParentMode: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(ParentNavTab.HOME) }
    var selectedChildId by remember { mutableStateOf<String?>(null) }
    var selectedChannelTarget by remember { mutableStateOf<ChannelTarget?>(null) }
    var selectedChannelProfileId by remember { mutableStateOf<String?>(null) }
    var showAddChildDialog by remember { mutableStateOf(false) }
    var childToEdit by remember { mutableStateOf<ChildProfile?>(null) }
    var childToDelete by remember { mutableStateOf<ChildProfile?>(null) }

    val profileIds = remember(data.profiles) { data.profiles.map { it.id }.toSet() }
    val history = remember(data.history, profileIds) {
        data.history.filter { it.profileId in profileIds }
    }
    val blockedVideos = remember(data.blockedVideos, profileIds) {
        data.blockedVideos.filter { it.profileId in profileIds }
    }
    val selectedChild = data.profiles.firstOrNull { it.id == selectedChildId }
    val channelTarget = selectedChannelTarget
    val channelProfileId = selectedChannelProfileId

    if (channelTarget != null && channelProfileId != null) {
        ChannelScreen(
            target = channelTarget,
            profileId = channelProfileId,
            repository = channelRepository,
            onPlayVideo = onPlayVideo,
            onBack = {
                selectedChannelTarget = null
                selectedChannelProfileId = null
            }
        )
        return
    }

    if (selectedChild != null) {
        ChildManagementScreen(
            child = selectedChild,
            approvedChannels = data.channelsByProfile[selectedChild.id].orEmpty(),
            channelIndexStates = data.channelIndexStates,
            blockedVideos = data.blockedVideos.filter { it.profileId == selectedChild.id },
            watchedSecondsToday = data.watchedSecondsToday[selectedChild.id] ?: 0,
            actions = actions,
            onBack = { selectedChildId = null }
        )
        return
    }

    val sizeClass = LocalOsraWindowSizeClass.current
    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Row(modifier = Modifier.fillMaxSize()) {
            ParentSidebar(
                selectedTab = selectedTab,
                onSelect = { selectedTab = it },
                onExitParentMode = onExitParentMode
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = if (sizeClass == OsraWindowSizeClass.Compact) 20.dp else 40.dp,
                        vertical = if (sizeClass == OsraWindowSizeClass.Compact) 20.dp else 32.dp
                    )
            ) {
                when (selectedTab) {
                    ParentNavTab.HOME -> ParentHomeContent(
                        data = data,
                        history = history,
                        blockedVideos = blockedVideos,
                        onOpenChild = { selectedChildId = it.id },
                        onPlayVideo = onPlayVideo
                    )

                    ParentNavTab.CHILDREN -> ParentChildrenContent(
                        data = data,
                        onOpenChild = { selectedChildId = it.id },
                        onAddChild = { showAddChildDialog = true },
                        onEditChild = { childToEdit = it },
                        onDeleteChild = { childToDelete = it }
                    )
                    ParentNavTab.SEARCH -> ParentSearchScreen(
                        data = data,
                        actions = actions,
                        extractor = extractor,
                        onOpenChannel = { target, profileId ->
                            selectedChannelTarget = target
                            selectedChannelProfileId = profileId
                        },
                        onPlayVideo = onPlayVideo
                    )

                    ParentNavTab.SETTINGS -> ParentSettingsContent(
                        language = language,
                        verifyParentPin = verifyParentPin,
                        onChangeParentPin = onChangeParentPin,
                        onLanguageChange = onLanguageChange,
                        onExitParentMode = onExitParentMode
                    )
                }
            }
        }
    }

    if (showAddChildDialog) {
        ChildFormDialog(
            title = stringResource(Res.string.dialog_add_child_title),
            confirmLabel = stringResource(Res.string.btn_save),
            onDismiss = { showAddChildDialog = false },
            onConfirm = { name, gender ->
                actions.addChild(name, gender)
                showAddChildDialog = false
            }
        )
    }

    val editTarget = childToEdit
    if (editTarget != null) {
        ChildFormDialog(
            title = stringResource(Res.string.dialog_edit_child_title),
            initialName = editTarget.name,
            initialGender = editTarget.gender,
            confirmLabel = stringResource(Res.string.btn_save),
            onDismiss = { childToEdit = null },
            onConfirm = { name, gender ->
                actions.updateChild(editTarget.copy(name = name, gender = gender))
                childToEdit = null
            }
        )
    }

    val deleteTarget = childToDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { childToDelete = null },
            title = { Text(stringResource(Res.string.dialog_delete_child_title)) },
            text = {
                Text(
                    stringResource(
                        Res.string.dialog_delete_child_message,
                        deleteTarget.name
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        actions.deleteChild(deleteTarget)
                        childToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text(stringResource(Res.string.btn_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { childToDelete = null }) {
                    Text(stringResource(Res.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun ParentSidebar(
    selectedTab: ParentNavTab,
    onSelect: (ParentNavTab) -> Unit,
    onExitParentMode: () -> Unit
) {
    val sizeClass = LocalOsraWindowSizeClass.current
    val compact = sizeClass == OsraWindowSizeClass.Compact
    Column(
        modifier = Modifier
            .width(if (compact) 86.dp else if (sizeClass == OsraWindowSizeClass.Medium) 220.dp else 280.dp)
            .fillMaxHeight()
            .background(BgWhite)
            .padding(
                horizontal = if (compact) 8.dp else 18.dp,
                vertical = if (compact) 16.dp else 24.dp
            )
    ) {
        Text(
            text = stringResource(Res.string.app_name),
            fontSize = if (compact) 16.sp else 28.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = TealPrimary,
            maxLines = 1
        )
        if (!compact) {
            Text(
                text = stringResource(Res.string.parent_shell_title),
                fontSize = 12.sp,
                color = TextMuted
            )
        }
        Spacer(modifier = Modifier.height(if (compact) 12.dp else 18.dp))
        HorizontalDivider(color = BorderNeutral.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(if (compact) 8.dp else 14.dp))

        parentNavItems.forEach { item ->
            val selected = item.tab == selectedTab
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) TealSubtle else Color.Transparent)
                    .clickable { onSelect(item.tab) }
                    .padding(
                        horizontal = if (compact) 8.dp else 14.dp,
                        vertical = 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (compact) {
                    Arrangement.Center
                } else {
                    Arrangement.spacedBy(12.dp)
                }
            ) {
                Icon(
                    painter = painterResource(item.icon),
                    contentDescription = stringResource(item.label),
                    tint = if (selected) TealPrimary else TextMuted,
                    modifier = Modifier.size(22.dp)
                )
                if (!compact) {
                    Text(
                        text = stringResource(item.label),
                        fontSize = 16.sp,
                        fontWeight = if (selected) {
                            androidx.compose.ui.text.font.FontWeight.Bold
                        } else {
                            androidx.compose.ui.text.font.FontWeight.Normal
                        },
                        color = if (selected) TealPrimary else TextPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        if (compact) {
            IconButton(onClick = onExitParentMode) {
                Icon(
                    painter = painterResource(Res.drawable.ic_logout),
                    contentDescription = stringResource(Res.string.exit_parent_mode),
                    tint = TealPrimary
                )
            }
        } else {
            OutlinedButton(
                onClick = onExitParentMode,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(Res.string.exit_parent_mode))
            }
        }
    }
}

@Composable
private fun ParentHomeContent(
    data: ParentDashboardData,
    history: List<WatchHistory>,
    blockedVideos: List<BlockedVideo>,
    onOpenChild: (ChildProfile) -> Unit,
    onPlayVideo: (PlayableVideo) -> Unit
) {
    Text(
        text = stringResource(Res.string.parent_home_title),
        fontSize = 32.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        color = TextPrimary
    )
    Text(
        text = stringResource(Res.string.parent_shell_subtitle),
        fontSize = 14.sp,
        color = TextSecondary
    )
    Spacer(modifier = Modifier.height(24.dp))

    SummaryCards(
        listOf(
            SummarySpec(
                Res.drawable.ic_children,
                stringResource(Res.string.parent_summary_children),
                data.profiles.size,
                PastelBlue
            ),
            SummarySpec(
                Res.drawable.ic_playlist,
                stringResource(Res.string.parent_summary_channels),
                data.channelsCounts.values.sum(),
                PastelMint
            ),
            SummarySpec(
                Res.drawable.ic_block,
                stringResource(Res.string.parent_summary_blocked),
                blockedVideos.size,
                PastelLavender
            ),
            SummarySpec(
                Res.drawable.ic_hourglass,
                stringResource(Res.string.parent_summary_history),
                history.size,
                PastelYellow
            )
        )
    )

    Spacer(modifier = Modifier.height(22.dp))

    ParentSectionCard(title = stringResource(Res.string.parent_children_overview)) {
        if (data.profiles.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_children),
                fontSize = 13.sp,
                color = TextMuted
            )
        } else {
            data.profiles.forEach { profile ->
                ChildOverviewRow(
                    profile = profile,
                    channelsCount = data.channelsCounts[profile.id] ?: 0,
                    watchedSecondsToday = data.watchedSecondsToday[profile.id] ?: 0,
                    onClick = { onOpenChild(profile) }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    val sizeClass = LocalOsraWindowSizeClass.current
    if (sizeClass != OsraWindowSizeClass.Expanded) {
        HistorySection(
            title = stringResource(Res.string.parent_recent_history),
            data = data,
            history = history,
            onPlayVideo = onPlayVideo
        )
        Spacer(modifier = Modifier.height(14.dp))
        BlockedSection(
            title = stringResource(Res.string.parent_blocked_videos),
            blockedVideos = blockedVideos
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HistorySection(
                title = stringResource(Res.string.parent_recent_history),
                data = data,
                history = history,
                onPlayVideo = onPlayVideo,
                modifier = Modifier.weight(1f)
            )
            BlockedSection(
                title = stringResource(Res.string.parent_blocked_videos),
                blockedVideos = blockedVideos,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ParentChildrenContent(
    data: ParentDashboardData,
    onOpenChild: (ChildProfile) -> Unit,
    onAddChild: () -> Unit,
    onEditChild: (ChildProfile) -> Unit,
    onDeleteChild: (ChildProfile) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(Res.string.parent_children_title),
            fontSize = 32.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = TextPrimary
        )
        Button(onClick = onAddChild) {
            Text(stringResource(Res.string.btn_add_child))
        }
    }
    Spacer(modifier = Modifier.height(20.dp))

    ParentSectionCard(title = stringResource(Res.string.parent_summary_children)) {
        if (data.profiles.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_children),
                fontSize = 13.sp,
                color = TextMuted
            )
        } else {
            data.profiles.forEach { profile ->
                ChildOverviewRow(
                    profile = profile,
                    channelsCount = data.channelsCounts[profile.id] ?: 0,
                    watchedSecondsToday = data.watchedSecondsToday[profile.id] ?: 0,
                    onClick = { onOpenChild(profile) },
                    onEdit = { onEditChild(profile) },
                    onDelete = { onDeleteChild(profile) }
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun ParentSettingsContent(
    language: AppLanguage,
    verifyParentPin: (String) -> Boolean,
    onChangeParentPin: (String) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onExitParentMode: () -> Unit
) {
    var showChangePinDialog by remember { mutableStateOf(false) }
    Text(
        text = stringResource(Res.string.parent_settings_title),
        fontSize = 32.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        color = TextPrimary
    )
    Spacer(modifier = Modifier.height(20.dp))

    ParentSectionCard(title = stringResource(Res.string.settings_icon_desc)) {
        Text(
            text = stringResource(Res.string.language_label),
            fontSize = 15.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = language == AppLanguage.Arabic,
                onClick = { onLanguageChange(AppLanguage.Arabic) },
                label = { Text(stringResource(Res.string.language_arabic)) }
            )
            FilterChip(
                selected = language == AppLanguage.English,
                onClick = { onLanguageChange(AppLanguage.English) },
                label = { Text(stringResource(Res.string.language_english)) }
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(color = BorderNeutral.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                painter = painterResource(Res.drawable.ic_lock),
                contentDescription = null,
                tint = TealPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(Res.string.parent_pin_configured),
                fontSize = 14.sp,
                color = TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showChangePinDialog = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(Res.string.change_pin),
                fontSize = 14.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = TealPrimary
            )
            Text(
                text = stringResource(Res.string.btn_change),
                fontSize = 12.sp,
                color = TealPrimary
            )
        }

        Spacer(modifier = Modifier.height(22.dp))
        Button(onClick = onExitParentMode) {
            Text(stringResource(Res.string.exit_parent_mode))
        }
    }

    if (showChangePinDialog) {
        ChangeParentPinDialog(
            title = stringResource(Res.string.change_pin),
            requireCurrentPin = true,
            verifyCurrentPin = verifyParentPin,
            onSavePin = onChangeParentPin,
            onDismiss = { showChangePinDialog = false }
        )
    }
}

@Composable
private fun ParentPlaceholder(
    icon: DrawableResource,
    title: String,
    body: String
) {
    Text(
        text = title,
        fontSize = 32.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        color = TextPrimary
    )
    Spacer(modifier = Modifier.height(20.dp))
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .clip(CircleShape)
                    .background(TealLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = TealPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = body,
                fontSize = 14.sp,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun SummaryCards(cards: List<SummarySpec>) {
    val sizeClass = LocalOsraWindowSizeClass.current
    when (sizeClass) {
        OsraWindowSizeClass.Compact -> Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            cards.forEach { card ->
                SummaryCard(
                    icon = card.icon,
                    label = card.label,
                    value = card.value,
                    color = card.color,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        OsraWindowSizeClass.Medium -> Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            cards.chunked(2).forEach { rowCards ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowCards.forEach { card ->
                        SummaryCard(
                            icon = card.icon,
                            label = card.label,
                            value = card.value,
                            color = card.color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        OsraWindowSizeClass.Expanded -> Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            cards.forEach { card ->
                SummaryCard(
                    icon = card.icon,
                    label = card.label,
                    value = card.value,
                    color = card.color,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HistorySection(
    title: String,
    data: ParentDashboardData,
    history: List<WatchHistory>,
    onPlayVideo: (PlayableVideo) -> Unit,
    modifier: Modifier = Modifier
) {
    ParentSectionCard(title = title, modifier = modifier) {
        if (history.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_history),
                fontSize = 13.sp,
                color = TextMuted
            )
        } else {
            val names = data.profiles.associate { it.id to it.name }
            history.take(10).forEach { entry ->
                HistoryRow(
                    entry = entry,
                    childName = names[entry.profileId].orEmpty(),
                    onClick = {
                        onPlayVideo(
                            PlayableVideo(
                                videoId = entry.videoId,
                                videoUrl = "https://www.youtube.com/watch?v=${entry.videoId}",
                                title = entry.title,
                                channelName = entry.channelName,
                                channelUrl = entry.channelUrl,
                                thumbnailUrl = entry.thumbnailUrl,
                                durationSeconds = entry.durationSeconds
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun BlockedSection(
    title: String,
    blockedVideos: List<BlockedVideo>,
    modifier: Modifier = Modifier
) {
    ParentSectionCard(title = title, modifier = modifier) {
        if (blockedVideos.isEmpty()) {
            Text(
                text = stringResource(Res.string.no_blocked_videos),
                fontSize = 13.sp,
                color = TextMuted
            )
        } else {
            blockedVideos.take(10).forEach { video ->
                BlockedVideoRow(video = video)
            }
        }
    }
}

@Composable
private fun SummaryCard(
    icon: DrawableResource,
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = color),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = TealPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = value.toString(),
                fontSize = 28.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = label,
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun ChildOverviewRow(
    profile: ChildProfile,
    channelsCount: Int,
    watchedSecondsToday: Long,
    onClick: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val compact = LocalOsraWindowSizeClass.current == OsraWindowSizeClass.Compact
    val watchedMinutes = (watchedSecondsToday / 60).toInt()
    val hasLimit = profile.timeLimitEnabled && profile.dailyLimitMinutes > 0
    val remainingMinutes = if (hasLimit) {
        (profile.dailyLimitMinutes - watchedMinutes).coerceAtLeast(0)
    } else {
        null
    }

    if (compact) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BgCream.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .clickable(enabled = onClick != null) { onClick?.invoke() }
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProfileAvatar(profile = profile, size = 44.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        fontSize = 15.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = stringResource(Res.string.approved_channels_count, channelsCount),
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_edit),
                            contentDescription = stringResource(Res.string.btn_edit_child),
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_delete),
                            contentDescription = stringResource(Res.string.btn_delete),
                            tint = ErrorRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(Res.string.watched_today, watchedMinutes),
                    fontSize = 11.sp,
                    color = TextSecondary
                )
                Text(
                    text = if (hasLimit && remainingMinutes != null) {
                        stringResource(Res.string.remaining_today, remainingMinutes)
                    } else {
                        stringResource(Res.string.no_daily_limit)
                    },
                    fontSize = 11.sp,
                    color = if (hasLimit && remainingMinutes == 0) ErrorRed else TealPrimary
                )
            }
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BgCream.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatar(profile = profile, size = 52.dp)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.name,
                fontSize = 16.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = stringResource(Res.string.approved_channels_count, channelsCount),
                fontSize = 12.sp,
                color = TextMuted
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(Res.string.watched_today, watchedMinutes),
                fontSize = 12.sp,
                color = TextSecondary
            )
            Text(
                text = if (hasLimit && remainingMinutes != null) {
                    stringResource(Res.string.remaining_today, remainingMinutes)
                } else {
                    stringResource(Res.string.no_daily_limit)
                },
                fontSize = 12.sp,
                color = if (hasLimit && remainingMinutes == 0) ErrorRed else TealPrimary
            )
        }
        if (onEdit != null) {
            IconButton(onClick = onEdit) {
                Icon(
                    painter = painterResource(Res.drawable.ic_edit),
                    contentDescription = stringResource(Res.string.btn_edit_child),
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(Res.drawable.ic_delete),
                    contentDescription = stringResource(Res.string.btn_delete),
                    tint = ErrorRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun HistoryRow(
    entry: WatchHistory,
    childName: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(84.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(TealLight),
            contentAlignment = Alignment.Center
        ) {
            NetworkImage(
                url = "https://i.ytimg.com/vi/${entry.videoId}/hqdefault.jpg",
                contentDescription = entry.title,
                modifier = Modifier.fillMaxSize(),
                fallback = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_play),
                            contentDescription = null,
                            tint = TealPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                fontSize = 13.sp,
                color = TextPrimary,
                maxLines = 1
            )
            val positionLabel = if (entry.completedAtEpochMs > 0L) {
                stringResource(Res.string.history_completed)
            } else {
                formatPosition(entry.lastPositionMs)
            }
            Text(
                text = listOf(childName, positionLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                fontSize = 11.sp,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun BlockedVideoRow(video: BlockedVideo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(84.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(TealLight),
            contentAlignment = Alignment.Center
        ) {
            NetworkImage(
                url = "https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg",
                contentDescription = video.videoTitle,
                modifier = Modifier.fillMaxSize(),
                fallback = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.ic_block),
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.videoTitle,
                fontSize = 13.sp,
                color = TextPrimary,
                maxLines = 1
            )
            Text(
                text = video.channelName,
                fontSize = 11.sp,
                color = TextMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ParentSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

private fun formatPosition(positionMs: Long): String {
    val totalSeconds = (positionMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
