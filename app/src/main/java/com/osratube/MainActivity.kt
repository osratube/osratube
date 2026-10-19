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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NewPipe.init(AppDownloader.init())
        val database = AppDatabase.getDatabase(this)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot(database = database)
                }
            }
        }
    }
}

@Composable
fun AppRoot(database: AppDatabase) {
    val currentProfileId = "default_child"
    val channelDao = database.channelDao()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val channels by channelDao.getChannelsForProfile(currentProfileId).collectAsState(initial = emptyList())
    var selectedChannel by remember { mutableStateOf<AllowedChannel?>(null) }
    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    // إضافة قناة أولى افتراضية (NASA) عند تشغيل التطبيق لأول مرة إن كانت القاعدة فارغة
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            if (channelDao.getChannelCount(currentProfileId) == 0) {
                channelDao.insertChannel(
                    AllowedChannel(
                        profileId = currentProfileId,
                        channelId = "NASA",
                        channelName = "NASA",
                        channelUrl = "https://www.youtube.com/@NASA"
                    )
                )
            }
        }
    }

    // تحديد القناة المختارة تلقائياً عند تحميل القنوات
    LaunchedEffect(channels) {
        if (selectedChannel == null && channels.isNotEmpty()) {
            selectedChannel = channels.first()
        }
    }

    // صمام الأمان المركزي (Central Whitelist Check): لا يُسمح بتشغيل أي فيديو دون التحقق
    fun onAttemptPlayVideo(video: StreamInfoItem) {
        scope.launch(Dispatchers.IO) {
            val isAllowed = channelDao.isChannelAllowed(
                profileId = currentProfileId,
                channelUrl = selectedChannel?.channelUrl ?: "",
                channelName = video.uploaderName
            ) > 0

            withContext(Dispatchers.Main) {
                if (isAllowed) {
                    selectedVideo = video
                } else {
                    Toast.makeText(context, "ممنوع: هذا الفيديو لا ينتمي للقائمة البيضاء المعتمدة!", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    if (selectedVideo != null) {
        VideoPlayerScreen(
            video = selectedVideo!!,
            onClose = { selectedVideo = null }
        )
    } else {
        Scaffold(
            topBar = {
                Column(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer)) {
                    TopAppBar(
                        title = { Text("قنواتي المسموحة (القائمة البيضاء)") },
                        actions = {
                            Button(
                                onClick = { showAddDialog = true },
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                Text("+ إضافة قناة")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )

                    // شريط القنوات المسموحة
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
                                label = { Text(channel.channelName) },
                                trailingIcon = {
                                    if (channels.size > 1) {
                                        Text(
                                            text = "✕",
                                            modifier = Modifier.clickable {
                                                scope.launch(Dispatchers.IO) {
                                                    channelDao.deleteChannel(channel)
                                                    if (selectedChannel?.id == channel.id) {
                                                        selectedChannel = null
                                                    }
                                                }
                                            },
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            )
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
                if (selectedChannel != null) {
                    ChannelVideosScreen(
                        channel = selectedChannel!!,
                        onVideoClick = { video -> onAttemptPlayVideo(video) }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }

    // نافذة إضافة قناة جديدة
    if (showAddDialog) {
        AddChannelDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { inputUrl ->
                showAddDialog = false
                scope.launch(Dispatchers.IO) {
                    try {
                        val fullUrl = if (inputUrl.startsWith("http")) inputUrl else "https://www.youtube.com/${inputUrl.trim()}"
                        val info = ChannelInfo.getInfo(ServiceList.YouTube, fullUrl)
                        channelDao.insertChannel(
                            AllowedChannel(
                                profileId = currentProfileId,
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
                            Toast.makeText(context, "تعذر جلب القناة: تأكد من الرابط أو اسم المستخدم", Toast.LENGTH_LONG).show()
                        }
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
fun ChannelVideosScreen(channel: AllowedChannel, onVideoClick: (StreamInfoItem) -> Unit) {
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
            videos.isEmpty() -> {
                Text(text = "لم يتم العثور على فيديوهات في هذه القناة.")
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(videos) { video ->
                        VideoItemRow(video = video, onClick = { onVideoClick(video) })
                    }
                }
            }
        }
    }
}

@Composable
fun VideoPlayerScreen(video: StreamInfoItem, onClose: () -> Unit) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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

    LaunchedEffect(video.url) {
        withContext(Dispatchers.IO) {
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
                Log.e("OsraTube", "فشل الاستخراج بعد عدة محاولات", lastError)
                withContext(Dispatchers.Main) {
                    errorMessage = lastError?.localizedMessage ?: "فشل استخراج الفيديو"
                    isLoading = false
                }
            }
        }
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