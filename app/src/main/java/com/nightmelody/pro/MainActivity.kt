package com.nightmelody.pro

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

private val Night = Color(0xFF090611)
private val Panel = Color(0xFF171126)
private val Violet = Color(0xFF9A67FF)
private val Gold = Color(0xFFE6C47A)

internal fun formatTime(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1000L
    return String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L)
}

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NightMelodyScreen() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NightMelodyScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var currentTitle by remember { mutableStateOf("آمادهٔ پخش") }
    var currentArtist by remember { mutableStateOf("NIGHT MELODY PRO") }
    var currentArtwork by remember { mutableStateOf<Uri?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("عنوان") }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("آهنگ‌ها") }
    val collections = remember { LibraryCollections(context) }
    var favorites by remember { mutableStateOf(collections.favorites()) }
    var currentPosition by remember { mutableFloatStateOf(0f) }
    var totalDuration by remember { mutableFloatStateOf(1f) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var currentTrackId by remember { mutableLongStateOf(-1L) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var sleepMinutes by remember { mutableIntStateOf(30) }
    val sleepTimer = remember { SleepTimer { controller?.pause() } }

    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    var lastPermissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }

    suspend fun scan() {
        if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
            tracks = emptyList()
            playbackError = "مجوز دسترسی به فایل‌های صوتی فعال نیست؛ ابتدا مجوز را دوباره صادر کن."
            return
        }
        runCatching { withContext(Dispatchers.IO) { MusicRepository(context).loadTracks() } }
            .onSuccess { tracks = it; playbackError = null }
            .onFailure { error ->
                playbackError = if (error is SecurityException) {
                    tracks = emptyList()
                    "دسترسی کتابخانهٔ موسیقی لغو شده است؛ مجوز فایل‌های صوتی را دوباره فعال کن."
                } else {
                    "خواندن کتابخانهٔ موسیقی ناموفق بود؛ دوباره اسکن را امتحان کن."
                }
            }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        lastPermissionGranted = granted
        if (granted) {
            scope.launch { scan() }
        } else {
            tracks = emptyList()
            playbackError = "بدون مجوز فایل‌های صوتی، کتابخانه قابل بارگذاری نیست. از تنظیمات برنامه دسترسی را فعال کن."
        }
    }

    val lifecycleOwner = context as? LifecycleOwner
    DisposableEffect(lifecycleOwner, permission) {
        val lifecycle = lifecycleOwner?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                if (granted != lastPermissionGranted) {
                    lastPermissionGranted = granted
                    if (granted) {
                        scope.launch { scan() }
                    } else {
                        tracks = emptyList()
                        playbackError = "دسترسی کتابخانهٔ موسیقی لغو شده است؛ مجوز فایل‌های صوتی را دوباره فعال کن."
                    }
                }
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            scan()
        } else {
            permissionLauncher.launch(permission)
        }
    }

    DisposableEffect(context) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future: ListenableFuture<MediaController> =
            MediaController.Builder(context, token).buildAsync()
        future.addListener({
            try {
                controller = future.get()
                playbackError = null
            } catch (failure: Exception) {
                controller = null
                playbackError = "اتصال به موتور پخش برقرار نشد؛ برنامه را نبند، دوباره تلاش کن."
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            MediaController.releaseFuture(future)
            controller = null
            isPlaying = false
        }
    }

    LaunchedEffect(controller) {
        while (true) {
            controller?.let { player ->
                currentPosition = player.currentPosition.coerceAtLeast(0L).toFloat()
                totalDuration = (player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: 1L).toFloat()
                shuffleEnabled = player.shuffleModeEnabled
                repeatMode = player.repeatMode
                playbackSpeed = player.playbackParameters.speed
            }
            delay(450)
        }
    }

    DisposableEffect(controller) {
        val activeController = controller
        val savedSpeed = context.getSharedPreferences("night_melody_playback", android.content.Context.MODE_PRIVATE)
            .getFloat("speed", 1f).coerceIn(0.5f, 2f)
        fun applySavedSpeedIfAvailable() {
            val player = activeController ?: return
            if (player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH) &&
                player.playbackParameters.speed != savedSpeed
            ) {
                player.setPlaybackSpeed(savedSpeed)
            }
        }
        val listener = object : Player.Listener {
            override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
                applySavedSpeedIfAvailable()
            }
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
                playbackSpeed = playbackParameters.speed
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                isPlaying = false
                playbackError = when (error.errorCode) {
                    androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FAILED,
                    androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> "قالب یا کُدک این فایل صوتی پشتیبانی نمی‌شود."
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "فایل پیدا نشد یا دسترسی خواندن آن وجود ندارد."
                    else -> "پخش این فایل با خطا متوقف شد. فایل دیگری را امتحان کن."
                }
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentTrackId = mediaItem?.mediaId?.toLongOrNull() ?: -1L
                if (currentTrackId > 0L) collections.recordPlay(currentTrackId)
            }
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                currentTitle = mediaMetadata.title?.toString() ?: "در حال پخش"
                currentArtist = mediaMetadata.artist?.toString() ?: "هنرمند ناشناس"
                currentArtwork = mediaMetadata.artworkUri
            }
        }
        activeController?.addListener(listener)
        applySavedSpeedIfAvailable()
        onDispose { activeController?.removeListener(listener) }
    }

    DisposableEffect(sleepTimer) {
        onDispose { sleepTimer.cancel() }
    }

    val librarySource = if (selectedTab == "تاریخچه") {
        val byId = tracks.associateBy { it.id }
        collections.recentlyPlayed().mapNotNull { byId[it] }
    } else tracks
    val filtered = librarySource.filter { track ->
        (track.title.contains(query, true) || track.artist.contains(query, true) || track.album.contains(query, true)) &&
            (!favoritesOnly || track.id in favorites)
    }.let { list ->
        when (sortMode) {
            "هنرمند" -> list.sortedBy { it.artist.lowercase() }
            "آلبوم" -> list.sortedWith(compareBy<MusicTrack> { it.album.lowercase() }.thenBy { it.title.lowercase() })
            "محبوب‌ترین" -> list.sortedByDescending { collections.playCount(it.id) }
            "تازه‌پخش‌شده" -> {
                val recentOrder = collections.recentlyPlayed()
                    .withIndex()
                    .associate { entry -> entry.value to entry.index }
                list.sortedBy { recentOrder[it.id] ?: Int.MAX_VALUE }
            }
            "مدت‌زمان" -> list.sortedByDescending { it.durationMs }
            else -> list.sortedBy { it.title.lowercase() }
        }
    }

    fun startPlayback(selectedTrack: MusicTrack, queueTracks: List<MusicTrack>) {
        val player = controller
        if (player == null) {
            playbackError = "موتور پخش هنوز آماده نیست؛ چند لحظه صبر کن و دوباره آهنگ را انتخاب کن."
            return
        }
        val startIndex = queueTracks.indexOfFirst { it.id == selectedTrack.id }
        if (startIndex < 0) {
            playbackError = "این آهنگ دیگر در فهرست فعلی وجود ندارد؛ کتابخانه را تازه‌سازی کن."
            return
        }
        try {
            val queue = queueTracks.map { queued ->
                MediaItem.Builder()
                    .setUri(queued.uri)
                    .setMediaId(queued.id.toString())
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(queued.title)
                            .setArtist(queued.artist)
                            .setAlbumTitle(queued.album)
                            .setArtworkUri(queued.albumArtUri)
                            .build()
                    )
                    .build()
            }
            playbackError = null
            player.setMediaItems(queue, startIndex, 0L)
            player.prepare()
            player.play()
            currentTitle = selectedTrack.title
            currentArtist = selectedTrack.artist
            currentArtwork = selectedTrack.albumArtUri
            showNowPlaying = true
        } catch (failure: RuntimeException) {
            playbackError = "شروع پخش ممکن نشد؛ دسترسی فایل را بررسی کن یا آهنگ دیگری را امتحان کن."
        }
    }

    fun togglePlayback() {
        val player = controller
        if (player == null) {
            playbackError = "اتصال به موتور پخش هنوز آماده نیست؛ چند لحظه صبر کن و دوباره امتحان کن."
            return
        }
        if (player.mediaItemCount == 0) {
            playbackError = "ابتدا یک آهنگ از کتابخانه انتخاب کن."
            return
        }
        if (!player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)) {
            playbackError = "در حال حاضر فرمان پخش در دسترس نیست؛ دوباره تلاش کن."
            return
        }
        runCatching {
            if (player.isPlaying) {
                player.pause()
            } else {
                playbackError = null
                if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                    player.prepare()
                }
                player.play()
            }
        }.onFailure {
            playbackError = "فرمان پخش اجرا نشد؛ آهنگ را دوباره از کتابخانه انتخاب کن."
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Night, surface = Panel, primary = Violet,
            secondary = Gold, onBackground = Color.White, onSurface = Color.White
        )
    ) {
        Scaffold(
            containerColor = Night,
            topBar = {
                if (!showNowPlaying) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF241735), Color(0xFF100B1B), Night)),
                            RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp)
                        )
                        .border(1.dp, Color(0xFF49375F), RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(48.dp)
                                .background(Brush.linearGradient(listOf(Violet, Gold)), RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFFFFE7B0).copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("NM", color = Night, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("NIGHT MELODY", color = Gold, fontSize = 11.sp, letterSpacing = 2.8.sp, fontWeight = FontWeight.Bold)
                            Text("PRO", color = Color.White, fontSize = 34.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold)
                            Text(stringResource(R.string.app_tagline), color = Color(0xFFB9A9D0), fontSize = 10.sp, letterSpacing = 0.3.sp)
                        }
                        IconButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                                    scope.launch { scan() }
                                } else permissionLauncher.launch(permission)
                            },
                            modifier = Modifier.background(Color.White.copy(alpha = 0.055f), CircleShape)
                                .border(1.dp, Color(0xFF59446F), CircleShape)
                        ) { Icon(Icons.Default.Refresh, "تازه‌سازی کتابخانه", tint = Gold) }
                        Spacer(Modifier.width(7.dp))
                        IconButton(
                            onClick = { selectedTab = "تنظیمات" },
                            modifier = Modifier.background(Color.White.copy(alpha = 0.055f), CircleShape)
                                .border(1.dp, Color(0xFF59446F), CircleShape)
                        ) { Icon(Icons.Default.Settings, "تنظیمات", tint = Color.White) }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth()
                            .background(Color(0xFF21182F).copy(alpha = 0.82f), RoundedCornerShape(17.dp))
                            .border(1.dp, Color(0xFF5B4773).copy(alpha = 0.75f), RoundedCornerShape(17.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, null, tint = Violet)
                        Spacer(Modifier.width(8.dp))
                        TextField(
                            value = query, onValueChange = { query = it },
                            placeholder = { Text("جست‌وجوی آهنگ، هنرمند یا آلبوم", color = Color(0xFF8F849F), fontSize = 12.sp) },
                            modifier = Modifier.weight(1f), singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = Gold
                            )
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("خانه", "آهنگ‌ها", "تاریخچه", "پلی‌لیست", "متن", "مرورگر", "تنظیمات").forEach { tab ->
                            val selected = selectedTab == tab
                            TextButton(
                                onClick = { selectedTab = tab; showNowPlaying = false },
                                modifier = Modifier
                                    .background(
                                        if (selected) Color(0xFF3A2A50) else Color.White.copy(alpha = 0.035f),
                                        RoundedCornerShape(13.dp)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) Gold.copy(alpha = 0.55f) else Color(0xFF49375F),
                                        RoundedCornerShape(13.dp)
                                    )
                            ) {
                                Text(
                                    tab,
                                    color = if (selected) Gold else Color(0xFFC5B9D4),
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
                }
            },
            bottomBar = {
                if (!showNowPlaying) {
                Column(Modifier.background(Panel).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { showNowPlaying = true }, verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).background(Brush.linearGradient(listOf(Violet, Gold)), CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Album, null, tint = Night, modifier = Modifier.size(28.dp)) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(currentTitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text("NIGHT MELODY PRO", color = Gold, fontSize = 11.sp)
                        }
                        IconButton(onClick = { controller?.seekToPreviousMediaItem() }) { Icon(Icons.Default.SkipPrevious, null, tint = Color.White) }
                        IconButton(onClick = { togglePlayback() }) {
                            Icon(if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled, null, tint = Gold, modifier = Modifier.size(38.dp))
                        }
                        IconButton(onClick = { controller?.seekToNextMediaItem() }) { Icon(Icons.Default.SkipNext, null, tint = Color.White) }
                        IconButton(onClick = { showQueueDialog = true }) { Icon(Icons.Default.QueueMusic, "صف پخش", tint = Gold) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
                        }) { Icon(Icons.Default.Shuffle, "Shuffle", tint = if (shuffleEnabled) Gold else Color.Gray) }
                        Column(Modifier.weight(1f)) {
                            Slider(
                                value = currentPosition.coerceIn(0f, totalDuration),
                                onValueChange = { currentPosition = it },
                                onValueChangeFinished = { controller?.seekTo(currentPosition.toLong()) },
                                valueRange = 0f..totalDuration.coerceAtLeast(1f),
                                colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Violet, inactiveTrackColor = Color.DarkGray)
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatTime(currentPosition.toLong()), color = Color.Gray, fontSize = 10.sp)
                                Text(formatTime(totalDuration.toLong()), color = Color.Gray, fontSize = 10.sp)
                            }
                        }
                        IconButton(onClick = {
                            controller?.let {
                                it.repeatMode = when (it.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            }
                        }) {
                            Icon(if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                "Repeat", tint = if (repeatMode == Player.REPEAT_MODE_OFF) Color.Gray else Gold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
                if (!showNowPlaying) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR COLLECTION  /  NIGHT SESSION", color = Gold, fontSize = 9.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.Bold)
                        Text(
                            when (selectedTab) {
                                "تاریخچه" -> "آخرین شنیده‌ها"
                                "خانه" -> "شب، موسیقی و آرامش"
                                "پلی‌لیست" -> "مجموعه‌های موسیقی"
                                "مرورگر" -> "مرورگر آنلاین"
                                "تنظیمات" -> "شخصی‌سازی تجربه"
                                else -> "کتابخانهٔ موسیقی"
                            },
                            color = Color.White, fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold
                        )
                        Text("فضایی برای کشف و شنیدن دوباره", color = Color(0xFF9E91B0), fontSize = 10.sp)
                    }
                    Column(
                        Modifier.background(Color(0xFF21182F), RoundedCornerShape(15.dp))
                            .border(1.dp, Color(0xFF55436C), RoundedCornerShape(15.dp))
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(tracks.size.toString().padStart(2, '0'), color = Gold, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Text("آهنگ", color = Color(0xFFB9AFC8), fontSize = 9.sp)
                    }
                }
                Spacer(Modifier.height(16.dp))
                }
                if (!showNowPlaying && selectedTab in listOf("خانه", "آهنگ‌ها")) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = !favoritesOnly,
                            onClick = { favoritesOnly = false },
                            label = { Text("همه") },
                            leadingIcon = { Icon(Icons.Default.LibraryMusic, null, modifier = Modifier.size(16.dp)) }
                        )
                        Spacer(Modifier.width(8.dp))
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text("علاقه‌مندی‌ها") },
                            leadingIcon = { Icon(Icons.Default.Favorite, null, modifier = Modifier.size(16.dp)) }
                        )
                        Spacer(Modifier.weight(1f))
                        Box {
                            TextButton(onClick = { sortMenuExpanded = true }) {
                                Icon(Icons.Default.Sort, null, tint = Gold)
                                Spacer(Modifier.width(4.dp))
                                Text(sortMode, color = Gold)
                                Icon(Icons.Default.ArrowDropDown, null, tint = Gold)
                            }
                            DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                                listOf("عنوان", "هنرمند", "آلبوم", "محبوب‌ترین", "تازه‌پخش‌شده", "مدت‌زمان").forEach { mode ->
                                    DropdownMenuItem(text = { Text(mode) }, onClick = { sortMode = mode; sortMenuExpanded = false })
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                playbackError?.let { message ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                        color = Color(0xFF3B202B), shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF9C5266))
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(message, color = Color(0xFFFFDCE3), fontSize = 11.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { playbackError = null; controller?.let { it.prepare(); it.play() } }) { Text("تلاش دوباره", color = Gold) }
                        }
                    }
                }
                if (showNowPlaying) {
                    NowPlayingScreen(
                        title = currentTitle,
                        artist = currentArtist,
                        artworkUri = currentArtwork,
                        isPlaying = isPlaying,
                        positionMs = currentPosition.toLong(),
                        durationMs = totalDuration.toLong(),
                        shuffle = shuffleEnabled,
                        repeatMode = repeatMode,
                        speed = playbackSpeed,
                        onSpeedChange = { speed ->
                            controller?.let { player ->
                                if (player.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH)) {
                                    player.setPlaybackSpeed(speed)
                                    context.getSharedPreferences("night_melody_playback", android.content.Context.MODE_PRIVATE)
                                        .edit().putFloat("speed", speed).apply()
                                }
                            }
                        },
                        onBack = { showNowPlaying = false },
                        onPlayPause = { togglePlayback() },
                        onPrevious = { controller?.seekToPreviousMediaItem() },
                        onNext = { controller?.seekToNextMediaItem() },
                        onSeek = { controller?.seekTo(it) },
                        onShuffle = { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } },
                        onRepeat = {
                            controller?.let {
                                it.repeatMode = when (it.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                                    else -> Player.REPEAT_MODE_OFF
                                }
                            }
                        }
                    )
                } else if (selectedTab == "تنظیمات") {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.sleep_timer), color = Color.White, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.sleep_timer_description), color = Color.Gray, fontSize = 11.sp)
                            }
                            Button(onClick = { showSleepTimer = true }) { Text(stringResource(R.string.set_sleep_timer)) }
                        }
                        Spacer(Modifier.height(12.dp))
                        LanguageSelector()
                        Spacer(Modifier.height(12.dp))
                        AudioTuningScreen(Modifier.weight(1f))
                    }
                } else if (selectedTab == "متن") {
                    LyricsScreen(trackId = currentTrackId, positionMs = currentPosition.toLong(), modifier = Modifier.weight(1f))
                } else if (selectedTab == "مرورگر") {
                    BrowserScreen(Modifier.weight(1f))
                } else if (selectedTab == "پلی‌لیست") {
                    PlaylistsScreen(tracks = tracks, collections = collections) { selectedTrack ->
                        startPlayback(selectedTrack, tracks)
                    }
                } else if (tracks.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.LibraryMusic, null, tint = Violet, modifier = Modifier.size(58.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("هنوز آهنگی پیدا نشده", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("مجوز دسترسی به موسیقی را بده و دوباره تازه‌سازی کن.", color = Color.Gray, fontSize = 12.sp)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = {
                                if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                                    scope.launch { scan() }
                                } else permissionLauncher.launch(permission)
                            }) { Text("اسکن کتابخانه") }
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filtered, key = { it.id }) { track ->
                            Row(
                                Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF211831), Color(0xFF151021))), RoundedCornerShape(16.dp))
                                    .border(1.dp, Color(0xFF3E3155), RoundedCornerShape(16.dp))
                                    .clickable { startPlayback(track, filtered) }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(Color(0xFF39245C), Color(0xFF171126))), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.MusicNote, null, tint = Gold, modifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                    Text("${track.artist} • ${track.album}", color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                                }
                                IconButton(onClick = {
                                    val next = track.id !in favorites
                                    collections.setFavorite(track.id, next)
                                    favorites = collections.favorites()
                                }) {
                                    Icon(
                                        if (track.id in favorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        "علاقه‌مندی",
                                        tint = if (track.id in favorites) Gold else Color.Gray
                                    )
                                }
                                Icon(Icons.Default.PlayArrow, null, tint = Gold)
                            }
                        }
                    }
                }
            }
        }
        if (showQueueDialog) {
            AlertDialog(
                onDismissRequest = { showQueueDialog = false },
                title = { Text("صف پخش") },
                text = {
                    val player = controller
                    if (player == null || player.mediaItemCount == 0) {
                        Text("صف پخش خالی است.")
                    } else {
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items((0 until player.mediaItemCount).toList(), key = { i -> player.getMediaItemAt(i).mediaId + "_" + i }) { index ->
                                val item = player.getMediaItemAt(index)
                                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.mediaMetadata.title?.toString() ?: "آهنگ بدون عنوان", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (index == player.currentMediaItemIndex) "در حال پخش" else "جایگاه " + (index + 1), color = if (index == player.currentMediaItemIndex) Gold else Color.Gray, fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { if (index > 0) player.moveMediaItem(index, index - 1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, "بالا") }
                                    IconButton(onClick = { if (index < player.mediaItemCount - 1) player.moveMediaItem(index, index + 1) }, enabled = index < player.mediaItemCount - 1) { Icon(Icons.Default.KeyboardArrowDown, "پایین") }
                                    IconButton(onClick = { player.removeMediaItem(index) }) { Icon(Icons.Default.Close, "حذف", tint = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showQueueDialog = false }) { Text("بستن") } },
                dismissButton = { TextButton(onClick = { controller?.clearMediaItems(); showQueueDialog = false }) { Text("پاک‌کردن صف") } }
            )
        }
        if (showSleepTimer) {
            AlertDialog(
                onDismissRequest = { showSleepTimer = false },
                title = { Text("تایمر خواب") },
                text = {
                    Column {
                        Text("مدت زمان تا توقف پخش")
                        listOf(15, 30, 45, 60, 90).forEach { minutes ->
                            Row(
                                Modifier.fillMaxWidth().clickable { sleepMinutes = minutes }.padding(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = sleepMinutes == minutes, onClick = { sleepMinutes = minutes })
                                Text(minutes.toString() + " دقیقه")
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { sleepTimer.start(sleepMinutes); showSleepTimer = false }) { Text("شروع") }
                },
                dismissButton = {
                    TextButton(onClick = { sleepTimer.cancel(); showSleepTimer = false }) { Text("لغو تایمر") }
                }
            )
        }
    }
}