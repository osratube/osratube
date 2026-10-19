@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.media3.common.util.UnstableApi::class
)

package com.osratube

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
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


/**
 * يجلب فيديوهات تبويب "الفيديوهات" فقط من القناة (بدون أي تبويب احتياطي)،
 * ويستبعد الشورتس. إذا لم يوجد تبويب الفيديوهات يعيد قائمة فارغة.
 * يجب استدعاؤها من خيط خلفي (Dispatchers.IO).
 */
import org.schabi.newpipe.extractor.playlist.PlaylistInfo   // أضفه مع بقية الاستيرادات

enum class AppScreenState {
    PROFILE_PICKER,
    PIN_KEYPAD,
    CHILD_FEED,
    VIDEO_PLAYER,
    PARENT_DASHBOARD,
    TIME_OVER_SCREEN
}

fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// =========================================================================
// فلترة الشورتس وجلب فيديوهات القناة العادية فقط
// =========================================================================
fun isShortVideo(video: StreamInfoItem): Boolean {
    val isShortUrl = video.url.contains("/shorts/")
    val isConfirmedShortDuration = video.duration in 1..59 // فقط إذا كانت المدة معروفة ومؤكدة بين 1 و 59 ثانية
    return isShortUrl || isConfirmedShortDuration
}

fun loadChannelVideos(channelUrl: String): List<StreamInfoItem> {
    val fullUrl = if (channelUrl.startsWith("http")) channelUrl
    else "https://www.youtube.com/${channelUrl.trim()}"
    val info = ChannelInfo.getInfo(ServiceList.YouTube, fullUrl)

    Log.d("OsraTube", "channel=${info.name} id=${info.id} tabs=" +
            info.tabs.map { "${it.url} ${it.contentFilters}" })

    // 1) تبويب "الفيديوهات"
    val videosTab = info.tabs.firstOrNull { tab ->
        tab.contentFilters?.any { it.equals("videos", ignoreCase = true) } == true
    } ?: info.tabs.firstOrNull { it.url.contains("/videos") }

    if (videosTab != null) {
        try {
            val items = ChannelTabInfo.getInfo(ServiceList.YouTube, videosTab)
                .relatedItems.filterIsInstance<StreamInfoItem>()
            Log.d("OsraTube", "تبويب الفيديوهات: ${items.size} عنصر")
            val clean = items.filterNot { isShortVideo(it) }
            if (clean.isNotEmpty()) return clean
        } catch (e: Exception) {
            Log.e("OsraTube", "فشل تبويب الفيديوهات", e)
        }
    }

    // 2) احتياطي: قائمة الفيديوهات الطويلة التلقائية UULF (بلا شورتس)
    val channelId = info.id
    if (channelId.startsWith("UC")) {
        try {
            val uulf = "UULF" + channelId.removePrefix("UC")
            val playlist = PlaylistInfo.getInfo(
                ServiceList.YouTube, "https://www.youtube.com/playlist?list=$uulf"
            )
            val items = playlist.relatedItems.filterNot { isShortVideo(it) }
            Log.d("OsraTube", "قائمة UULF: ${items.size} عنصر")
            return items
        } catch (e: Exception) {
            Log.e("OsraTube", "فشلت قائمة UULF", e)
        }
    }

    return emptyList()
}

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
                    color = Color(0xFFFDFBF7)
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
    var currentScreen by remember { mutableStateOf(AppScreenState.PROFILE_PICKER) }

    val activeProfile = remember(profiles, activeProfileId) {
        profiles.find { it.id == activeProfileId } ?: profiles.firstOrNull()
    }

    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }
    var selectedChannelUrl by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            if (channelDao.getProfilesCount() == 0) {
                val p1 = ChildProfile(id = "child_1", name = "لينا", dailyLimitMinutes = 0)
                val p2 = ChildProfile(id = "child_2", name = "أحمد", dailyLimitMinutes = 0)
                val p3 = ChildProfile(id = "child_3", name = "سارة", dailyLimitMinutes = 30)

                channelDao.insertProfile(p1)
                channelDao.insertProfile(p2)
                channelDao.insertProfile(p3)

                channelDao.insertChannel(AllowedChannel(profileId = p1.id, channelId = "NASA", channelName = "NASA", channelUrl = "https://www.youtube.com/@NASA"))
                channelDao.insertChannel(AllowedChannel(profileId = p2.id, channelId = "TEDEd", channelName = "TED-Ed", channelUrl = "https://www.youtube.com/@TEDEd"))
                channelDao.insertChannel(AllowedChannel(profileId = p2.id, channelId = "NASA", channelName = "NASA", channelUrl = "https://www.youtube.com/@NASA"))
                channelDao.insertChannel(AllowedChannel(profileId = p3.id, channelId = "NASA", channelName = "NASA", channelUrl = "https://www.youtube.com/@NASA"))
            }
        }
    }

    fun onAttemptPlayVideo(video: StreamInfoItem, currentChannelUrl: String) {
        val profile = activeProfile ?: return

        if (timeLimitManager.hasReachedLimit(profile.id, profile.dailyLimitMinutes)) {
            currentScreen = AppScreenState.TIME_OVER_SCREEN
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
                    selectedChannelUrl = currentChannelUrl
                    currentScreen = AppScreenState.VIDEO_PLAYER
                } else {
                    Toast.makeText(context, "ممنوع: هذا المحتوى خارج القائمة المعتمدة!", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    when (currentScreen) {
        AppScreenState.PROFILE_PICKER -> {
            ProfilePickerScreen(
                profiles = profiles,
                channelDao = channelDao,
                onSelectProfile = { profile ->
                    activeProfileId = profile.id
                    currentScreen = AppScreenState.CHILD_FEED
                },
                onOpenSettings = { currentScreen = AppScreenState.PIN_KEYPAD }
            )
        }

        AppScreenState.PIN_KEYPAD -> {
            CustomPinKeypadScreen(
                pinManager = pinManager,
                onCancel = { currentScreen = AppScreenState.PROFILE_PICKER },
                onSuccess = { currentScreen = AppScreenState.PARENT_DASHBOARD }
            )
        }

        AppScreenState.CHILD_FEED -> {
            ChildHomeScreen(
                channelDao = channelDao,
                activeProfile = activeProfile,
                onSwitchAccount = { currentScreen = AppScreenState.PROFILE_PICKER },
                onVideoClick = { video, channelUrl -> onAttemptPlayVideo(video, channelUrl) }
            )
        }

        AppScreenState.VIDEO_PLAYER -> {
            if (selectedVideo != null && activeProfile != null) {
                VideoPlayerScreen(
                    video = selectedVideo!!,
                    channelUrl = selectedChannelUrl,
                    activeProfile = activeProfile,
                    sponsorBlockManager = sponsorBlockManager,
                    timeLimitManager = timeLimitManager,
                    onSelectSuggestedVideo = { nextVideo, nextChannelUrl ->
                        selectedVideo = nextVideo
                        selectedChannelUrl = nextChannelUrl
                    },
                    onTimeLimitReached = {
                        currentScreen = AppScreenState.TIME_OVER_SCREEN
                    },
                    onClose = {
                        selectedVideo = null
                        currentScreen = AppScreenState.CHILD_FEED
                    }
                )
            }
        }

        AppScreenState.TIME_OVER_SCREEN -> {
            TimeOverScreen(
                onBackToProfiles = { currentScreen = AppScreenState.PROFILE_PICKER }
            )
        }

        AppScreenState.PARENT_DASHBOARD -> {
            ParentDashboardScreen(
                channelDao = channelDao,
                pinManager = pinManager,
                sponsorBlockManager = sponsorBlockManager,
                profiles = profiles,
                activeProfile = activeProfile,
                onSelectProfile = { activeProfileId = it.id },
                onExitParentMode = { currentScreen = AppScreenState.PROFILE_PICKER }
            )
        }
    }
}

// =========================================================================
// 1. شاشة اختيار الحساب (الصورة 1)
// =========================================================================
@Composable
fun ProfilePickerScreen(
    profiles: List<ChildProfile>,
    channelDao: ChannelDao,
    onSelectProfile: (ChildProfile) -> Unit,
    onOpenSettings: () -> Unit
) {
    val ringColors = listOf(
        Color(0xFFF48FB1),
        Color(0xFF64B5F6),
        Color(0xFF81C784),
        Color(0xFFFFB74D)
    )

    Scaffold(containerColor = Color(0xFFFDFBF7)) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.dp, Color(0xFFEADBCE), CircleShape)
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⚙️", fontSize = 18.sp)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "أهلاً بكم في أسرتيوب!",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2B2D42),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "اختر حسابك للبدء في المغامرة:",
                fontSize = 16.sp,
                color = Color(0xFF4A4E69),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(profiles) { index, profile ->
                    val ringColor = ringColors[index % ringColors.size]
                    val channelsCount by channelDao.getChannelsForProfile(profile.id).collectAsState(initial = emptyList())

                    ChildProfileCard(
                        profile = profile,
                        ringColor = ringColor,
                        channelsCount = channelsCount.size,
                        onClick = { onSelectProfile(profile) }
                    )
                }
            }
        }
    }
}

@Composable
fun ChildProfileCard(
    profile: ChildProfile,
    ringColor: Color,
    channelsCount: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(115.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .border(3.5.dp, ringColor, CircleShape)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(ringColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (profile.name.contains("أحمد") || profile.name.contains("يوسف")) "👦" else "👧",
                    fontSize = 42.sp
                )
            }

            Spacer(modifier = Modifier.width(20.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.name,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2B2D42)
                    )
                    if (profile.dailyLimitMinutes > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("⌛", fontSize = 18.sp)
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "$channelsCount قنوات معتمدة",
                    fontSize = 13.sp,
                    color = Color(0xFF6C757D)
                )
            }
        }
    }
}

// =========================================================================
// 2. شاشة الـ PIN المخصصة (الصورة 2)
// =========================================================================
@Composable
fun CustomPinKeypadScreen(
    pinManager: PinManager,
    onCancel: () -> Unit,
    onSuccess: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    BackHandler { onCancel() }

    Scaffold(containerColor = Color(0xFFFDFBF7)) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                IconButton(onClick = onCancel) {
                    Text("←", fontSize = 26.sp, color = Color(0xFF2B2D42))
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "أدخل الرقم السري",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2B2D42)
                )

                Spacer(modifier = Modifier.height(32.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until 4) {
                        val isFilled = i < pin.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (isFilled) Color(0xFF4A4E69) else Color(0xFFD1D5DB))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(2.dp)
                        .background(Color(0xFFE5E7EB))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = errorMessage ?: if (pinManager.isLockedOut()) "تم إيقاف المحاولات مؤقتاً، انتظر 30 ثانية" else "",
                    color = Color(0xFFE53935),
                    fontSize = 14.sp
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val buttonRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("إلغاء", "0", "⌫")
                )

                for (row in buttonRows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        for (key in row) {
                            KeypadButton(
                                text = key,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (pinManager.isLockedOut()) return@KeypadButton

                                    when (key) {
                                        "إلغاء" -> onCancel()
                                        "⌫" -> {
                                            if (pin.isNotEmpty()) {
                                                pin = pin.dropLast(1)
                                                errorMessage = null
                                            }
                                        }
                                        else -> {
                                            if (pin.length < 4) {
                                                val newPin = pin + key
                                                pin = newPin
                                                errorMessage = null

                                                if (newPin.length == 4) {
                                                    if (pinManager.verifyPin(newPin)) {
                                                        onSuccess()
                                                    } else {
                                                        errorMessage = "رقم سري غير صحيح"
                                                        pin = ""
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
fun KeypadButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val borderColor = Color(0xFF006D77)

    Box(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(BorderStroke(1.5.dp, borderColor), RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = if (text.length > 1) 16.sp else 26.sp,
            fontWeight = FontWeight.Bold,
            color = borderColor
        )
    }
}

// =========================================================================
// 3. شاشة تغذية الطفل الرئيسية (مزودة بنظام المحاولات وكاشف الأخطاء)
// =========================================================================
@Composable
fun ChildHomeScreen(
    channelDao: ChannelDao,
    activeProfile: ChildProfile?,
    onSwitchAccount: () -> Unit,
    onVideoClick: (StreamInfoItem, String) -> Unit
) {
    val channels by channelDao.getChannelsForProfile(activeProfile?.id ?: "").collectAsState(initial = emptyList())
    val blockedIds by channelDao.getBlockedVideoIds(activeProfile?.id ?: "").collectAsState(initial = emptyList())

    var combinedVideos by remember(activeProfile?.id) { mutableStateOf<List<Pair<StreamInfoItem, String>>>(emptyList()) }
    var isLoading by remember(activeProfile?.id) { mutableStateOf(true) }
    var errorMessage by remember(activeProfile?.id) { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableStateOf(0) }

    val cardPastels = listOf(
        Color(0xFFFFEE93),
        Color(0xFFA8E6CF),
        Color(0xFFA8E6CF),
        Color(0xFFFFEE93),
        Color(0xFFDED2F9),
        Color(0xFFA8E6CF)
    )

    LaunchedEffect(channels, activeProfile?.id, reloadTrigger) {
        if (channels.isEmpty()) {
            isLoading = false
            combinedVideos = emptyList()
            return@LaunchedEffect
        }

        isLoading = true
        errorMessage = null

        withContext(Dispatchers.IO) {
            val allItems = mutableListOf<Pair<StreamInfoItem, String>>()
            var lastCaughtError: String? = null

            for (channel in channels) {
                var success = false

                // 3 محاولات لكل قناة لضمان عدم توقف الطلب
                for (attempt in 1..3) {
                    try {
                        // تبويب "الفيديوهات" فقط، بدون احتياط، وبدون شورتس
                        val channelVideos = loadChannelVideos(channel.channelUrl)

                        if (channelVideos.isNotEmpty()) {
                            allItems.addAll(channelVideos.map { it to channel.channelUrl })
                            success = true
                            break
                        }
                    } catch (e: Exception) {
                        lastCaughtError = "${channel.channelName}: ${e.localizedMessage}"
                        Log.e("OsraTube", "محاولة $attempt فشلت لقناة: ${channel.channelName}", e)
                        delay(400)
                    }
                }
            }

            withContext(Dispatchers.Main) {
                combinedVideos = allItems
                if (allItems.isEmpty() && lastCaughtError != null) {
                    errorMessage = lastCaughtError
                }
                isLoading = false
            }
        }
    }

    val visibleVideos = remember(combinedVideos, blockedIds) {
        combinedVideos.filterNot { (video, _) ->
            val vid = video.url.substringAfter("v=").substringBefore("&")
            blockedIds.contains(vid)
        }
    }

    Scaffold(
        containerColor = Color(0xFFFDFBF7),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .border(3.dp, Color(0xFFF48FB1), CircleShape)
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFEBEE)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (activeProfile?.name?.contains("أحمد") == true || activeProfile?.name?.contains("يوسف") == true) "👦" else "👧",
                            fontSize = 32.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = activeProfile?.name ?: "",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2B2D42)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onSwitchAccount() }
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF5DADE2)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("👤⇥", fontSize = 20.sp, color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "تغيير الحساب",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF4A4E69)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color(0xFF5DADE2))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("جاري تحضير الفيديوهات الممتعة...", color = Color(0xFF4A4E69))
                    }
                }
                channels.isEmpty() -> {
                    Text(
                        text = "لا توجد قنوات معتمدة بعد لهذا الملف الشخصي.\nيرجى مراجعة ولي الأمر لإضافة قنوات.",
                        textAlign = TextAlign.Center,
                        color = Color(0xFF6C757D)
                    )
                }
                errorMessage != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "تعذر تحميل الفيديوهات:\n$errorMessage",
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { reloadTrigger++ },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5DADE2))
                        ) {
                            Text("إعادة المحاولة 🔄")
                        }
                    }
                }
                visibleVideos.isEmpty() -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "القنوات المسجلة: ${channels.joinToString { it.channelName }}\nولكن لم يعثر على فيديوهات فيها.",
                            color = Color(0xFF6C757D),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { reloadTrigger++ },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5DADE2))
                        ) {
                            Text("إعادة المحاولة 🔄")
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 20.dp, top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(visibleVideos) { index, (video, channelUrl) ->
                            val pastelColor = cardPastels[index % cardPastels.size]
                            ChildVideoGridCard(
                                video = video,
                                bgColor = pastelColor,
                                onClick = { onVideoClick(video, channelUrl) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChildVideoGridCard(
    video: StreamInfoItem,
    bgColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10.5f)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                val videoId = video.url.substringAfter("v=").substringBefore("&")
                val fallbackUrl = if (videoId.isNotBlank()) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else null
                val imageUrl = video.thumbnails.maxByOrNull { it.width }?.url ?: fallbackUrl

                AsyncImage(
                    model = imageUrl,
                    contentDescription = video.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                val minutes = video.duration / 60
                val seconds = video.duration % 60
                val formattedDuration = String.format("%02d:%02d", minutes, seconds)

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = formattedDuration,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = video.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2B2D42),
                maxLines = 2,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFCC80)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🐻", fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = video.uploaderName,
                    fontSize = 11.sp,
                    color = Color(0xFF4A4E69),
                    maxLines = 1
                )
            }
        }
    }
}

// =========================================================================
// 4. مشغل الفيديو الاحترافي
// =========================================================================
data class QualityTrack(
    val label: String,
    val videoUrl: String,
    val audioUrl: String?
)

@Composable
fun VideoPlayerScreen(
    video: StreamInfoItem,
    channelUrl: String,
    activeProfile: ChildProfile,
    sponsorBlockManager: SponsorBlockManager,
    timeLimitManager: TimeLimitManager,
    onSelectSuggestedVideo: (StreamInfoItem, String) -> Unit,
    onTimeLimitReached: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var isFullscreen by remember { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableStateOf(0L) }
    var durationMs by remember { mutableStateOf(1L) }

    var availableQualities by remember { mutableStateOf<List<QualityTrack>>(emptyList()) }
    var currentQuality by remember { mutableStateOf<QualityTrack?>(null) }

    var dynamicSuggestedVideos by remember { mutableStateOf<List<Pair<StreamInfoItem, String>>>(emptyList()) }

    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val videoId = remember(video.url) { video.url.substringAfter("v=").substringBefore("&") }

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            onClose()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            exoPlayer.release()
        }
    }

    fun playTrack(track: QualityTrack, seekPos: Long = 0L) {
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(AppDownloader.USER_AGENT)

        if (track.audioUrl != null) {
            val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(track.videoUrl))
            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(track.audioUrl))
            val mergedSource = MergingMediaSource(videoSource, audioSource)
            exoPlayer.setMediaSource(mergedSource)
        } else {
            exoPlayer.setMediaItem(MediaItem.fromUri(track.videoUrl))
        }

        exoPlayer.prepare()
        if (seekPos > 0) exoPlayer.seekTo(seekPos)
        exoPlayer.playWhenReady = true
    }

    var sponsorSegments by remember { mutableStateOf<List<Pair<Long, Long>>>(emptyList()) }

    LaunchedEffect(video.url) {
        isLoading = true
        withContext(Dispatchers.IO) {
            if (sponsorBlockManager.isEnabled) {
                sponsorSegments = sponsorBlockManager.getSponsorSegments(videoId)
            }

            var streamInfo: StreamInfo? = null
            for (attempt in 1..3) {
                try {
                    streamInfo = StreamInfo.getInfo(ServiceList.YouTube, video.url)
                    if (streamInfo != null) break
                } catch (e: Exception) {
                    delay(400)
                }
            }

            if (streamInfo != null) {
                val bestAudio = streamInfo.audioStreams.maxByOrNull { it.averageBitrate }
                val tracks = mutableListOf<QualityTrack>()

                streamInfo.videoOnlyStreams.forEach { vStream ->
                    val res = vStream.resolution ?: ""
                    if (res.isNotBlank() && tracks.none { it.label == res }) {
                        tracks.add(QualityTrack(label = res, videoUrl = vStream.content, audioUrl = bestAudio?.content))
                    }
                }

                streamInfo.videoStreams.forEach { vStream ->
                    val res = vStream.resolution ?: "360p"
                    if (tracks.none { it.label == res }) {
                        tracks.add(QualityTrack(label = res, videoUrl = vStream.content, audioUrl = null))
                    }
                }

                tracks.sortByDescending { it.label.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }

                val preferred = tracks.firstOrNull { it.label.contains("720") }
                    ?: tracks.firstOrNull { it.label.contains("1080") }
                    ?: tracks.firstOrNull()

                // اقتراحات من تبويب "الفيديوهات" فقط، بدون شورتس
                val newSuggestions = try {
                    loadChannelVideos(channelUrl)
                        .filterNot { it.url == video.url }
                        .map { it to channelUrl }
                } catch (e: Exception) {
                    emptyList()
                }

                withContext(Dispatchers.Main) {
                    availableQualities = tracks
                    currentQuality = preferred
                    dynamicSuggestedVideos = newSuggestions
                    if (preferred != null) {
                        playTrack(preferred)
                        isLoading = false
                    } else {
                        errorMessage = "لا يوجد مسار بث متاح"
                        isLoading = false
                    }
                }
            } else {
                withContext(Dispatchers.Main) {
                    errorMessage = "فشل تشغيل الفيديو، يرجى المحاولة لاحقاً"
                    isLoading = false
                }
            }
        }
    }

    LaunchedEffect(isLoading) {
        if (!isLoading) {
            while (isActive) {
                delay(500)
                isPlaying = exoPlayer.isPlaying
                currentPositionMs = exoPlayer.currentPosition
                durationMs = if (exoPlayer.duration > 0) exoPlayer.duration else 1L

                if (exoPlayer.isPlaying) {
                    timeLimitManager.addWatchedSeconds(activeProfile.id, 1)

                    if (timeLimitManager.hasReachedLimit(activeProfile.id, activeProfile.dailyLimitMinutes)) {
                        exoPlayer.pause()
                        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        onTimeLimitReached()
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

    Scaffold(containerColor = if (isFullscreen) Color.Black else Color(0xFFFDFBF7)) { innerPadding ->
        if (isFullscreen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = false
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { showQualitySheet = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("${currentQuality?.label ?: "HD"} ⚙️", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Text(
                            text = video.name,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f))
                                .clickable { exoPlayer.seekTo((exoPlayer.currentPosition - 10000).coerceAtLeast(0)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("↺ 10", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.width(36.dp))

                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (isPlaying) "⏸" else "▶", color = Color(0xFFFF7043), fontSize = 28.sp)
                        }

                        Spacer(modifier = Modifier.width(36.dp))

                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.25f))
                                .clickable { exoPlayer.seekTo((exoPlayer.currentPosition + 10000).coerceAtMost(exoPlayer.duration)) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("10 ↻", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = {
                            isFullscreen = false
                            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }) {
                            Text("⛶", color = Color.White, fontSize = 20.sp)
                        }

                        val curSec = currentPositionMs / 1000
                        val durSec = durationMs / 1000
                        val timeFormatted = String.format("%02d:%02d", curSec / 60, curSec % 60)
                        val durFormatted = String.format("%02d:%02d", durSec / 60, durSec % 60)

                        Text(timeFormatted, color = Color.White, fontSize = 12.sp)

                        Slider(
                            value = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                            onValueChange = { ratio -> exoPlayer.seekTo((ratio * durationMs).toLong()) },
                            colors = SliderDefaults.colors(thumbColor = Color(0xFFFF7043), activeTrackColor = Color(0xFFFF7043)),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp)
                        )

                        Text(durFormatted, color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = false
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .clickable { onClose() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✕", color = Color.White, fontSize = 16.sp)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.4f))
                                    .clickable { exoPlayer.seekTo((exoPlayer.currentPosition - 10000).coerceAtLeast(0)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("↺ 10", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.width(28.dp))

                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(if (isPlaying) "⏸" else "▶", color = Color(0xFF2B2D42), fontSize = 24.sp)
                            }

                            Spacer(modifier = Modifier.width(28.dp))

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.4f))
                                    .clickable { exoPlayer.seekTo((exoPlayer.currentPosition + 10000).coerceAtMost(exoPlayer.duration)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("10 ↻", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Slider(
                                value = (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                                onValueChange = { ratio -> exoPlayer.seekTo((ratio * durationMs).toLong()) },
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFFFF7043)),
                                modifier = Modifier.weight(1f)
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { showQualitySheet = true }) {
                                    Text("⚙️", fontSize = 18.sp)
                                }
                                IconButton(onClick = {
                                    isFullscreen = true
                                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }) {
                                    Text("⛶", color = Color.White, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = video.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2B2D42)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFCC80)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🐻", fontSize = 14.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = video.uploaderName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF4A4E69)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFEADBCE).copy(alpha = 0.5f))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(dynamicSuggestedVideos) { (suggested, chUrl) ->
                        SuggestedVideoRowCard(
                            video = suggested,
                            onClick = { onSelectSuggestedVideo(suggested, chUrl) }
                        )
                    }
                }
            }
        }
    }

    if (showQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "الجودة",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2B2D42)
                )

                Spacer(modifier = Modifier.height(16.dp))

                availableQualities.forEach { track ->
                    val isSelected = currentQuality?.label == track.label
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) Color(0xFFD1F2EB) else Color.Transparent)
                            .clickable {
                                currentQuality = track
                                playTrack(track, exoPlayer.currentPosition)
                                showQualitySheet = false
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF00897B)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("✔", color = Color.White, fontSize = 12.sp)
                            }
                        } else {
                            Spacer(modifier = Modifier.size(24.dp))
                        }

                        Text(
                            text = track.label,
                            fontSize = 16.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color(0xFF00695C) else Color(0xFF2B2D42)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun SuggestedVideoRowCard(
    video: StreamInfoItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(88.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
            ) {
                val videoId = video.url.substringAfter("v=").substringBefore("&")
                val fallbackUrl = if (videoId.isNotBlank()) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else null
                val imageUrl = video.thumbnails.maxByOrNull { it.width }?.url ?: fallbackUrl

                AsyncImage(
                    model = imageUrl,
                    contentDescription = video.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("▶", color = Color.White, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = video.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2B2D42),
                    maxLines = 2,
                    lineHeight = 17.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = video.uploaderName,
                    fontSize = 11.sp,
                    color = Color(0xFF6C757D)
                )
            }
        }
    }
}

// =========================================================================
// 5. شاشة انتهاء وقت المشاهدة (الصورة 7)
// =========================================================================
@Composable
fun TimeOverScreen(onBackToProfiles: () -> Unit) {
    Scaffold(containerColor = Color(0xFFFDFBF7)) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(40.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Text("😴☀️", fontSize = 90.sp)
                    Box(
                        modifier = Modifier
                            .offset(x = 45.dp, y = 30.dp)
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.dp, Color(0xFFEADBCE), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("⌛", fontSize = 28.sp)
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))

                Text(
                    text = "انتهى وقت المشاهدة",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2B2D42),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "ارتح قليلاً وسنلتقي لاحقاً",
                    fontSize = 18.sp,
                    color = Color(0xFF4A4E69),
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = onBackToProfiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF7043))
            ) {
                Text(
                    text = "العودة لاختيار الحساب",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

// =========================================================================
// 6. لوحة تحكم ولي الأمر
// =========================================================================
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

    BackHandler { onExitParentMode() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("لوحة تحكم ولي الأمر 🔒") },
                actions = {
                    Button(
                        onClick = onExitParentMode,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("خروج")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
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
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ملفات الأطفال", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showAddProfileDialog = true }) { Text("+ إضافة طفل") }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(profiles) { profile ->
                                val isSelected = profile.id == activeProfile?.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { onSelectProfile(profile) },
                                    label = { Text(profile.name) }
                                )
                            }
                        }
                    }
                }
            }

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
                        OutlinedButton(onClick = { showTimeLimitDialog = true }) { Text("تعديل الوقت ⏳") }
                    }
                }
            }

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
                            Text("تخطي إعلانات المنتجات تلقائياً", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = isSponsorBlockActive,
                            onCheckedChange = {
                                isSponsorBlockActive = it
                                sponsorBlockManager.isEnabled = it
                            }
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("قنوات (${activeProfile?.name ?: ""})", style = MaterialTheme.typography.titleMedium)
                            Button(onClick = { showAddChannelDialog = true }) { Text("+ إضافة قناة") }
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
                                            scope.launch(Dispatchers.IO) { channelDao.deleteChannel(channel) }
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
        }
    }

    if (showTimeLimitDialog) {
        val curMinutes = activeProfile?.dailyLimitMinutes ?: 0
        var hoursText by remember { mutableStateOf(if (curMinutes >= 60) (curMinutes / 60).toString() else "") }
        var minutesText by remember { mutableStateOf(if (curMinutes % 60 > 0) (curMinutes % 60).toString() else "") }
        val presets = listOf(0 to "بدون حد", 15 to "15 د", 30 to "30 د", 45 to "45 د", 60 to "ساعة", 120 to "ساعتان")

        AlertDialog(
            onDismissRequest = { showTimeLimitDialog = false },
            title = { Text("تحديد وقت الشاشة اليومي ⏳") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("خيارات سريعة:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presets) { (mins, label) ->
                            FilterChip(
                                selected = curMinutes == mins,
                                onClick = {
                                    val curId = activeProfile?.id ?: return@FilterChip
                                    scope.launch(Dispatchers.IO) {
                                        channelDao.updateDailyLimit(curId, mins)
                                        withContext(Dispatchers.Main) { showTimeLimitDialog = false }
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    HorizontalDivider()

                    Text("أو تخصيص المدة:", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = hoursText,
                            onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() }) hoursText = it },
                            label = { Text("ساعات") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = minutesText,
                            onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() }) minutesText = it },
                            label = { Text("دقائق") },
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
                            withContext(Dispatchers.Main) { showTimeLimitDialog = false }
                        }
                    }
                ) { Text("حفظ") }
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
                    placeholder = { Text("مثال: يوسف") },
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
                }) { Text("حفظ") }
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
                    } catch (e: Exception) {
                        Log.e("OsraTube", "فشل إضافة القناة", e)
                    }
                }
            }
        )
    }
}

@Composable
fun AddChannelDialog(onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قناة جديدة") },
        text = {
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text("@TEDEd") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { if (text.isNotBlank()) onAdd(text.trim()) }) { Text("إضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}