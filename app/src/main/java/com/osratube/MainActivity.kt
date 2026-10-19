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

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot(database = database, pinManager = pinManager)
                }
            }
        }
    }
}

@Composable
fun AppRoot(database: AppDatabase, pinManager: PinManager) {
    val channelDao = database.channelDao()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val profiles by channelDao.getAllProfiles().collectAsState(initial = emptyList())
    var activeProfile by remember { mutableStateOf<ChildProfile?>(null) }

    var isParentMode by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var selectedVideo by remember { mutableStateOf<StreamInfoItem?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            if (channelDao.getProfilesCount() == 0) {
                val defaultId = "child_default"
                val defaultProfile = ChildProfile(id = defaultId, name = "طفلي")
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
        if (activeProfile == null && profiles.isNotEmpty()) {
            activeProfile = profiles.first()
        } else if (profiles.none { it.id == activeProfile?.id } && profiles.isNotEmpty()) {
            activeProfile = profiles.first()
        }
    }

    fun onAttemptPlayVideo(video: StreamInfoItem, currentChannelUrl: String) {
        val profileId = activeProfile?.id ?: return
        scope.launch(Dispatchers.IO) {
            val isAllowed = channelDao.isChannelAllowed(
                profileId = profileId,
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
                onClose = { selectedVideo = null }
            )
        }

        isParentMode -> {
            ParentDashboardScreen(
                channelDao = channelDao,
                pinManager = pinManager,
                profiles = profiles,
                activeProfile = activeProfile,
                onSelectProfile = { activeProfile = it },
                onExitParentMode = { isParentMode = false }
            )
        }

        else -> {
            ChildHomeScreen(
                channelDao = channelDao,
                profiles = profiles,
                activeProfile = activeProfile,
                onSelectProfile = { activeProfile = it },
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

@Composable
fun ChildHomeScreen(
    channelDao: ChannelDao,
    profiles: List<ChildProfile>,
    activeProfile: ChildProfile?,
    onSelectProfile: (ChildProfile) -> Unit,
    onOpenParentSettings: () -> Unit,
    onVideoClick: (StreamInfoItem, String) -> Unit
) {
    val channels by channelDao.getChannelsForProfile(activeProfile?.id ?: "").collectAsState(initial = emptyList())
    var selectedChannel by remember { mutableStateOf<AllowedChannel?>(null) }

    LaunchedEffect(channels) {
        if (channels.isNotEmpty() && (selectedChannel == null || channels.none { it.id == selectedChannel?.id })) {
            selectedChannel = channels.first()
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer)) {
                TopAppBar(
                    title = {
                        Text(text = "قنوات ${activeProfile?.name ?: ""}")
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

                // شريط التبديل بين الأطفال إذا كان هناك أكثر من طفل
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

                // شريط القنوات المسموحة لهذا الطفل فقط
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

@Composable
fun ParentDashboardScreen(
    channelDao: ChannelDao,
    pinManager: PinManager,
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

    val channels by channelDao.getChannelsForProfile(activeProfile?.id ?: "").collectAsState(initial = emptyList())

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
            verticalArrangement = Arrangement.spacedBy(20.dp)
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
                            Text("ملفات الأطفال الشخصية", style = MaterialTheme.typography.titleMedium)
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

            // القسم 2: إدارة القنوات المسموحة للطفل المحدد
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

            // القسم 3: إعدادات الأمان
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
                            Text(
                                "الرمز محمي بتشفير آمن Salted Hash",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { showChangePinDialog = true }) {
                            Text("تغيير الرمز")
                        }
                    }
                }
            }
        }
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
                            val newProfile = ChildProfile(id = UUID.randomUUID().toString(), name = profileName.trim())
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