@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.osratube

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
fun AppRoot() {
    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }

    if (selectedVideo == null) {
        ChannelVideosScreen(onVideoClick = { video ->
            selectedVideo = video
        })
    } else {
        VideoPlayerScreen(
            video = selectedVideo!!,
            onClose = { selectedVideo = null }
        )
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

            // محاولة جلب رابط الفيديو (حتى 3 محاولات تلقائياً)
            for (attempt in 1..3) {
                try {
                    streamInfo = StreamInfo.getInfo(ServiceList.YouTube, video.url)
                    if (streamInfo != null) break
                } catch (e: Exception) {
                    lastError = e
                    delay(400) // انتظار بسيط قبل إعادة المحاولة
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
fun ChannelVideosScreen(onVideoClick: (StreamInfoItem) -> Unit) {
    var videos by remember { mutableStateOf<List<StreamInfoItem>>(emptyList()) }
    var channelTitle by remember { mutableStateOf("جاري التحميل...") }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val testChannelUrl = "https://www.youtube.com/@NASA"

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val channelInfo = ChannelInfo.getInfo(ServiceList.YouTube, testChannelUrl)
                channelTitle = channelInfo.name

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = if (isLoading) "جاري الجلب..." else channelTitle) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                    Text(text = "لم يتم العثور على فيديوهات.")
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