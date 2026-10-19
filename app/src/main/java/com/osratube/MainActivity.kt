@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.osratube

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NewPipe.init(AppDownloader.init())
        val database = AppDatabase.getDatabase(this)
        val pinManager = PinManager(this)
        val sponsorBlockManager = SponsorBlockManager(this)
        val timeLimitManager = TimeLimitManager(this)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot(
                        database = database,
                        pinManager = pinManager,
                        sponsorBlockManager = sponsorBlockManager,
                        timeLimitManager = timeLimitManager
                    )
                }
            }
        }
    }
}

@Composable
fun AppRoot(
    database: AppDatabase,
    pinManager: PinManager,
    sponsorBlockManager: SponsorBlockManager,
    timeLimitManager: TimeLimitManager
) {
    val channelDao = database.channelDao()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val profiles by channelDao.getAllProfiles().collectAsState(initial = emptyList())
    var activeProfileId by remember { mutableStateOf<String?>(null) }

    // جلب البروفايل النشط دائماً بأحدث بياناته من قاعدة البيانات
    val activeProfile = remember(profiles, activeProfileId) {
        profiles.find { it.id == activeProfileId } ?: profiles.firstOrNull()
    }

    var isParentMode by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            if (channelDao.getProfilesCount() == 0) {
                val defaultId = "child_default"
                val defaultProfile = ChildProfile(id = defaultId, name = "طفلي", dailyLimitMinutes = 0)
                channelDao.insertProfile(defaultProfile)
                channelDao.insertChannel(
                    AllowedChannel(
                        profileId = defaultId,
                        channelId = "NASA",
                        channelName = "NASA",
                        channelUrl = "https://www.youtube.com/@NASA"
                    )
                )
            }
        }
    }

    LaunchedEffect(profiles) {
        if (activeProfileId == null && profiles.isNotEmpty()) {
            activeProfileId = profiles.first().id
        }
    }

    fun onAttemptPlayVideo(video: StreamInfoItem, currentChannelUrl: String) {
        val profile = activeProfile ?: return

        if (timeLimitManager.hasReachedLimit(profile.id, profile.dailyLimitMinutes)) {
            Toast.makeText(context, "انتهى وقت المشاهدة اليومي المخصص لك! 🌙", Toast.LENGTH_LONG).show()
            return
        }

        scope.launch(Dispatchers.IO) {
            val isAllowed = channelDao.isChannelAllowed(
                profileId = profile.id,
                channelUrl = currentChannelUrl,
                channelName = video.uploaderName
            ) > 0

            withContext(Dispatchers.Main) {
                if (isAllowed) {
                    selectedVideo = video
                } else {
                    Toast.makeText(context, "ممنوع: هذا المحتوى خارج القائمة البيضاء المعتمدة!", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    when {
        selectedVideo != null -> {
            VideoPlayerScreen(
                video = selectedVideo!!,
                activeProfile = activeProfile!!,
                sponsorBlockManager = sponsorBlockManager,
                timeLimitManager = timeLimitManager,
                onClose = { selectedVideo = null }
            )
        }

        isParentMode -> {
            ParentDashboardScreen(
                channelDao = channelDao,
                pinManager = pinManager,
                sponsorBlockManager = sponsorBlockManager,
                profiles = profiles,
                activeProfile = activeProfile,
                onSelectProfile = { activeProfileId = it.id },
                onExitParentMode = { isParentMode = false }
            )
        }

        else -> {
            ChildHomeScreen(
                channelDao = channelDao,
                timeLimitManager = timeLimitManager,
                profiles = profiles,
                activeProfile = activeProfile,
                onSelectProfile = { activeProfileId = it.id },
                onOpenParentSettings = { showPinDialog = true },
                onVideoClick = { video, channelUrl -> onAttemptPlayVideo(video, channelUrl) }
            )
        }
    }

    if (showPinDialog) {
        PinVerificationDialog(
            pinManager = pinManager,
            onDismiss = { showPinDialog = false },
            onSuccess = {
                showPinDialog = false
                isParentMode = true
            }
        )
    }
}

// ==========================================
// 1. شاشة الطفل الآمنة
// ==========================================
@Composable
fun ChildHomeScreen(
    channelDao: ChannelDao,
    timeLimitManager: TimeLimitManager,
    profiles: List<ChildProfile>,
    activeProfile: ChildProfile?,
    onSelectProfile: (ChildProfile) -> Unit,
    onOpenParentSettings: () -> Unit,
    onVideoClick: (StreamInfoItem, String) -> Unit
) {
    val channels by channelDao.getChannelsForProfile(activeProfile?.id ?: "").collectAsState(initial = emptyList())
    val blockedIds by channelDao.getBlockedVideoIds(activeProfile?.id ?: "").collectAsState(initial = emptyList())
    var selectedChannel by remember { mutableStateOf<AllowedChannel?>(null) }

    LaunchedEffect(channels) {
        if (channels.isNotEmpty() && (selectedChannel == null || channels.none { it.id == selectedChannel?.id })) {
            selectedChannel = channels.first()
        }
    }

    val remainingMinutes = remember(activeProfile) {
        activeProfile?.let { timeLimitManager.getRemainingMinutes(it.id, it.dailyLimitMinutes) } ?: -1
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer)) {
                TopAppBar(
                    title = {
                        Column {
                            Text(text = "قنوات ${activeProfile?.name ?: ""}")
                            if (remainingMinutes >= 0) {
                                Text(
                                    text = "⏳ المتبقي اليوم: $remainingMinutes دقيقة",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenParentSettings) {
                            Text("⚙️", fontSize = 20.sp)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )

                if (profiles.size > 1) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(profiles) { profile ->
                            val isCur = profile.id == activeProfile?.id
                            FilterChip(
                                selected = isCur,
                                onClick = { onSelectProfile(profile) },
                                label = { Text("👤 " + profile.name) }
                            )
                        }
                    }
                }

                if (channels.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(channels) { channel ->
                            val isSelected = channel.id == selectedChannel?.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedChannel = channel },
                                label = { Text(channel.channelName) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (channels.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "لا توجد قنوات معتمدة بعد لهذا الملف الشخصي.\nاضغط على ⚙️ بالرمز السري لإضافة قنوات.",
                        textAlign = TextAlign.Center
                    )
                }
            } else if (selectedChannel != null) {
                ChannelVideosScreen(
                    channel = selectedChannel!!,
                    blockedVideoIds = blockedIds,
                    onVideoClick = { video -> onVideoClick(video, selectedChannel!!.channelUrl) }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

// ==========================================
// 2. لوحة تحكم ولي الأمر
// ==========================================
@Composable
fun ParentDashboardScreen(
    channelDao: ChannelDao,
    pinManager: PinManager,
    sponsorBlockManager: SponsorBlockManager,
    profiles: List<ChildProfile>,
    activeProfile: ChildProfile?,
    onSelectProfile: (ChildProfile) -> Unit,
    onExitParentMode: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showAddChannelDialog by remember { mutableStateOf(false) }
    var showAddProfileDialog by remember { mutableStateOf(false) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var showTimeLimitDialog by remember { mutableStateOf(false) }

    var isSponsorBlockActive by remember { mutableStateOf(sponsorBlockManager.isEnabled) }

    val channels by channelDao.getChannelsForProfile(activeProfile?.id ?: "").collectAsState(initial = emptyList())
    val blockedVideos by channelDao.getBlockedVideos(activeProfile?.id ?: "").collectAsState(initial = emptyList())

    BackHandler {
        onExitParentMode()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("لوحة تحكم ولي الأمر 🔒") },
                actions = {
                    Button(
                        onClick = onExitParentMode,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("خروج لوضع الطفل")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // القسم 1: إدارة ملفات الأطفال
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ملفات الأطفال", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showAddProfileDialog = true }) {
                                Text("+ إضافة طفل")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(profiles) { profile ->
                                val isSelected = profile.id == activeProfile?.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectProfile(profile) },
                                    label = { Text(profile.name) },
                                    trailingIcon = {
                                        if (profiles.size > 1) {
                                            Text(
                                                text = "✕",
                                                modifier = Modifier.clickable {
                                                    scope.launch(Dispatchers.IO) {
                                                        channelDao.deleteChannelsForProfile(profile.id)
                                                        channelDao.deleteProfile(profile)
                                                    }
                                                },
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // القسم 2: تحديد وقت الشاشة اليومي
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("وقت الشاشة لـ (${activeProfile?.name ?: ""})", style = MaterialTheme.typography.titleMedium)
                            val limit = activeProfile?.dailyLimitMinutes ?: 0
                            val limitText = when {
                                limit <= 0 -> "غير محدود"
                                limit < 60 -> "$limit دقيقة يومياً"
                                limit % 60 == 0 -> "${limit / 60} ساعة يومياً"
                                else -> "${limit / 60} ساعة و ${limit % 60} دقيقة"
                            }
                            Text(limitText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        OutlinedButton(onClick = { showTimeLimitDialog = true }) {
                            Text("تعديل الوقت ⏳")
                        }
                    }
                }
            }

            // القسم 3: ميزة SponsorBlock
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("تخطي فقرات الرعاية (SponsorBlock)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "تخطي إعلانات المنتجات التي يروج لها صانع المحتوى داخل الفيديو تلقائياً",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isSponsorBlockActive,
                            onCheckedChange = {
                                isSponsorBlockActive = it
                                sponsorBlockManager.isEnabled = it
                                Toast.makeText(
                                    context,
                                    if (it) "تم تفعيل SponsorBlock" else "تم تعطيل SponsorBlock",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                }
            }

            // القسم 4: إدارة القنوات المسموحة
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("قنوات (${activeProfile?.name ?: ""})", style = MaterialTheme.typography.titleMedium)
                            Button(onClick = { showAddChannelDialog = true }) {
                                Text("+ إضافة قناة")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (channels.isEmpty()) {
                            Text("لا توجد قنوات معتمدة بعد لهذا الطفل.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                channels.forEach { channel ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(channel.channelName, style = MaterialTheme.typography.bodyLarge)
                                        IconButton(onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                channelDao.deleteChannel(channel)
                                            }
                                        }) {
                                            Text("حذف 🗑️", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // القسم 5: الفيديوهات المحظورة
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("الفيديوهات المحظورة لـ (${activeProfile?.name ?: ""})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (blockedVideos.isEmpty()) {
                            Text("لا توجد فيديوهات محظورة حالياً.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                blockedVideos.forEach { video ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(video.videoTitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                            Text(video.channelName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = {
                                            scope.launch(Dispatchers.IO) {
                                                channelDao.unblockVideo(video)
                                            }
                                        }) {
                                            Text("إلغاء الحظر")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // القسم 6: إعدادات الأمان
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("الرمز السري (PIN)", style = MaterialTheme.typography.titleMedium)
                            Text("تشفير آمن Salted Hash", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { showChangePinDialog = true }) {
                            Text("تغيير الرمز")
                        }
                    }
                }
            }
        }
    }

    // نافذة تحديد وقت الشاشة اليومي (خيارات سريعة + تخصيص يدوي بالساعات والدقائق)
    if (showTimeLimitDialog) {
        val curMinutes = activeProfile?.dailyLimitMinutes ?: 0
        var hoursText by remember { mutableStateOf(if (curMinutes >= 60) (curMinutes / 60).toString() else "") }
        var minutesText by remember { mutableStateOf(if (curMinutes % 60 > 0) (curMinutes % 60).toString() else "") }

        val presets = listOf(
            0 to "بدون حد",
            15 to "15 دقيقة",
            30 to "30 دقيقة",
            45 to "45 دقيقة",
            60 to "ساعة",
            120 to "ساعتان"
        )

        AlertDialog(
            onDismissRequest = { showTimeLimitDialog = false },
            title = { Text("تحديد وقت الشاشة اليومي ⏳") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("1. خيارات سريعة جاهزة:", style = MaterialTheme.typography.labelLarge)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presets) { (mins, label) ->
                            FilterChip(
                                selected = curMinutes == mins,
                                onClick = {
                                    val curId = activeProfile?.id ?: return@FilterChip
                                    scope.launch(Dispatchers.IO) {
                                        channelDao.updateDailyLimit(curId, mins)
                                        withContext(Dispatchers.Main) {
                                            showTimeLimitDialog = false
                                            Toast.makeText(context, "تم تحديد الوقت: $label", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    HorizontalDivider()

                    Text("2. أو تخصيص المدة يدوياً:", style = MaterialTheme.typography.labelLarge)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = hoursText,
                            onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() }) hoursText = it },
                            label = { Text("ساعات") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )

                        OutlinedTextField(
                            value = minutesText,
                            onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() }) minutesText = it },
                            label = { Text("دقائق") },
                            placeholder = { Text("30") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val curId = activeProfile?.id ?: return@Button
                        val h = hoursText.toIntOrNull() ?: 0
                        val m = minutesText.toIntOrNull() ?: 0
                        val totalMins = (h * 60) + m

                        scope.launch(Dispatchers.IO) {
                            channelDao.updateDailyLimit(curId, totalMins)
                            withContext(Dispatchers.Main) {
                                showTimeLimitDialog = false
                                Toast.makeText(context, "تم حفظ الوقت: $totalMins دقيقة", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text("حفظ وتطبيق")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimeLimitDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showAddProfileDialog) {
        var profileName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddProfileDialog = false },
            title = { Text("إضافة ملف طفل جديد") },
            text = {
                TextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    placeholder = { Text("مثال: مريم") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (profileName.isNotBlank()) {
                        scope.launch(Dispatchers.IO) {
                            val newProfile = ChildProfile(id = UUID.randomUUID().toString(), name = profileName.trim(), dailyLimitMinutes = 0)
                            channelDao.insertProfile(newProfile)
                            withContext(Dispatchers.Main) {
                                onSelectProfile(newProfile)
                                showAddProfileDialog = false
                            }
                        }
                    }
                }) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddProfileDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showAddChannelDialog) {
        AddChannelDialog(
            onDismiss = { showAddChannelDialog = false },
            onAdd = { inputUrl ->
                showAddChannelDialog = false
                val curId = activeProfile?.id ?: return@AddChannelDialog
                scope.launch(Dispatchers.IO) {
                    try {
                        val fullUrl = if (inputUrl.startsWith("http")) inputUrl else "https://www.youtube.com/${inputUrl.trim()}"
                        val info = ChannelInfo.getInfo(ServiceList.YouTube, fullUrl)
                        channelDao.insertChannel(
                            AllowedChannel(
                                profileId = curId,
                                channelId = info.id ?: info.name,
                                channelName = info.name,
                                channelUrl = fullUrl,
                                thumbnailUrl = info.avatars.firstOrNull()?.url ?: ""
                            )
                        )
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "تمت إضافة قناة ${info.name} بنجاح", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: Exception) {
                        Log.e("OsraTube", "فشل إضافة القناة", e)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "تعذر جلب القناة، تأكد من الرابط أو اسم المعرف", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    if (showChangePinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            title = { Text("تغيير رمز الـ PIN") },
            text = {
                TextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6) newPin = it },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    placeholder = { Text("أدخل رمزاً جديداً (4 إلى 6 أرقام)") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.length >= 4) {
                        pinManager.setPin(newPin)
                        Toast.makeText(context, "تم تغيير الرمز السري بنجاح", Toast.LENGTH_SHORT).show()
                        showChangePinDialog = false
                    } else {
                        Toast.makeText(context, "الرمز يجب ألا يقل عن 4 أرقام", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

// ==========================================
// 3. شاشة استعراض فيديوهات القناة
// ==========================================
@Composable
fun ChannelVideosScreen(
    channel: AllowedChannel,
    blockedVideoIds: List<String>,
    onVideoClick: (StreamInfoItem) -> Unit
) {
    var videos by remember { mutableStateOf<List<StreamInfoItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(channel.channelUrl) {
        isLoading = true
        errorMessage = null
        videos = emptyList()

        withContext(Dispatchers.IO) {
            try {
                val channelInfo = ChannelInfo.getInfo(ServiceList.YouTube, channel.channelUrl)

                val targetTab = channelInfo.tabs.firstOrNull { tab ->
                    tab.url.contains("video", ignoreCase = true) ||
                            tab.contentFilters?.any { it.contains("video", ignoreCase = true) } == true
                } ?: channelInfo.tabs.firstOrNull()
                ?: throw IllegalStateException("لم يتم العثور على أي تبويبات")

                var streamItems = ChannelTabInfo.getInfo(ServiceList.YouTube, targetTab)
                    .relatedItems
                    .filterIsInstance<StreamInfoItem>()

                if (streamItems.isEmpty()) {
                    for (tab in channelInfo.tabs) {
                        if (tab == targetTab) continue
                        val items = ChannelTabInfo.getInfo(ServiceList.YouTube, tab)
                            .relatedItems
                            .filterIsInstance<StreamInfoItem>()
                        if (items.isNotEmpty()) {
                            streamItems = items
                            break
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    videos = streamItems
                    isLoading = false
                }
            } catch (e: Exception) {
                Log.e("OsraTube", "Error fetching channel", e)
                withContext(Dispatchers.Main) {
                    errorMessage = e.localizedMessage ?: "حدث خطأ غير معروف"
                    isLoading = false
                }
            }
        }
    }

    val visibleVideos = remember(videos, blockedVideoIds) {
        videos.filterNot { video ->
            val vid = video.url.substringAfter("v=").substringBefore("&")
            blockedVideoIds.contains(vid)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator()
            }
            errorMessage != null -> {
                Text(
                    text = "خطأ: $errorMessage",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
            }
            visibleVideos.isEmpty() -> {
                Text(text = "لا توجد فيديوهات متاحة في هذه القناة.")
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(visibleVideos) { video ->
                        VideoItemRow(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
    }
}

// ==========================================
// 4. مشغل الفيديو
// ==========================================
@Composable
fun VideoPlayerScreen(
    video: StreamInfoItem,
    activeProfile: ChildProfile,
    sponsorBlockManager: SponsorBlockManager,
    timeLimitManager: TimeLimitManager,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val videoId = remember(video.url) { video.url.substringAfter("v=").substringBefore("&") }

    var isTimeOver by remember { mutableStateOf(false) }

    BackHandler {
        onClose()
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    var sponsorSegments by remember { mutableStateOf<List<Pair<Long, Long>>>(emptyList()) }

    LaunchedEffect(video.url) {
        withContext(Dispatchers.IO) {
            if (sponsorBlockManager.isEnabled) {
                sponsorSegments = sponsorBlockManager.getSponsorSegments(videoId)
            }

            var streamInfo: StreamInfo? = null
            var lastError: Exception? = null

            for (attempt in 1..3) {
                try {
                    streamInfo = StreamInfo.getInfo(ServiceList.YouTube, video.url)
                    if (streamInfo != null) break
                } catch (e: Exception) {
                    lastError = e
                    delay(400)
                }
            }

            if (streamInfo != null) {
                val playableStream = streamInfo.videoStreams.firstOrNull()
                if (playableStream != null) {
                    withContext(Dispatchers.Main) {
                        val mediaItem = MediaItem.fromUri(playableStream.content)
                        exoPlayer.setMediaItem(mediaItem)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                        isLoading = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        errorMessage = "لا يوجد مسار بث متاح لهذا الفيديو حالياً"
                        isLoading = false
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    errorMessage = lastError?.localizedMessage ?: "فشل استخراج الفيديو"
                    isLoading = false
                }
            }
        }
    }

    LaunchedEffect(isLoading) {
        if (!isLoading) {
            while (isActive) {
                delay(1000)
                if (exoPlayer.isPlaying) {
                    timeLimitManager.addWatchedSeconds(activeProfile.id, 1)

                    if (timeLimitManager.hasReachedLimit(activeProfile.id, activeProfile.dailyLimitMinutes)) {
                        exoPlayer.pause()
                        isTimeOver = true
                        break
                    }

                    val currentPos = exoPlayer.currentPosition
                    val segment = sponsorSegments.firstOrNull { currentPos in it.first until it.second }
                    if (segment != null) {
                        exoPlayer.seekTo(segment.second + 100)
                        Toast.makeText(context, "تم تخطي فقرة رعاية إعلانية ⚡", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    if (isTimeOver) {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("انتهى وقت المشاهدة اليومي 🌙") },
            text = { Text("أحسنت اليوم! لقد استهلكت وقت الشاشة المخصص لك. حان وقت الراحة أو ممارسة أنشطة أخرى.") },
            confirmButton = {
                Button(onClick = onClose) {
                    Text("حسناً")
                }
            }
        )
    }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("جاري تشغيل الفيديو...")
                    }
                }
                errorMessage != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(text = "خطأ: $errorMessage", color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onClose) {
                            Text("رجوع للقائمة")
                        }
                    }
                }
                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    PlayerView(ctx).apply {
                                        player = exoPlayer
                                        useController = true
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                                    .clickable { onClose() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "✕",
                                    color = Color.White,
                                    fontSize = 18.sp
                                )
                            }
                        }

                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = video.name,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = video.uploaderName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// 5. النوافذ المشتركة
// ==========================================
@Composable
fun PinVerificationDialog(
    pinManager: PinManager,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إعدادات الوالدين 🔒") },
        text = {
            Column {
                if (pinManager.isLockedOut()) {
                    Text(
                        text = "تم إيقاف المحاولات مؤقتاً بسبب تكرار الأخطاء، انتظر 30 ثانية.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text("أدخل رمز الـ PIN للمتابعة (الافتراضي: 0000):")
                    Spacer(modifier = Modifier.height(8.dp))
                    TextField(
                        value = pin,
                        onValueChange = {
                            if (it.length <= 6) {
                                pin = it
                                errorText = null
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        placeholder = { Text("••••") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorText != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = errorText!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!pinManager.isLockedOut()) {
                Button(onClick = {
                    if (pinManager.verifyPin(pin)) {
                        onSuccess()
                    } else {
                        errorText = "الرمز السري غير صحيح!"
                        pin = ""
                    }
                }) {
                    Text("دخول")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun AddChannelDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قناة جديدة للقائمة البيضاء") },
        text = {
            Column {
                Text("اكتب معرّف القناة (مثلاً: @TEDEd) أو رابط القناة الكامل:")
                Spacer(modifier = Modifier.height(8.dp))
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("@TEDEd") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onAdd(text.trim()) }
            ) {
                Text("إضافة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
fun VideoItemRow(video: StreamInfoItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column {
            val videoId = video.url.substringAfter("v=").substringBefore("&")
            val fallbackUrl = if (videoId.isNotBlank()) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else null
            val imageUrl = video.thumbnails.maxByOrNull { it.width }?.url ?: fallbackUrl

            AsyncImage(
                model = imageUrl,
                contentDescription = video.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                contentScale = ContentScale.Crop
            )

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = video.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))

                val minutes = video.duration / 60
                val seconds = video.duration % 60
                val formattedDuration = String.format("%02d:%02d", minutes, seconds)

                Text(
                    text = "${video.uploaderName} • $formattedDuration",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}