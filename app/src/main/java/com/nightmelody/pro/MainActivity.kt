package com.nightmelody.pro

import android.Manifest

import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

private val Night = Color(0xFF090611)
private val Panel = Color(0xFF171126)
private val Violet = Color(0xFF9A67FF)
private val Gold = Color(0xFFE6C47A)

// Keep the bottom bar focused; less-used library views remain available in the top tabs.
private val primaryNavigationDestinations = listOf(
    AppDestination.HOME,
    AppDestination.TRACKS,
    AppDestination.ALBUMS,
    AppDestination.ARTISTS,
    AppDestination.HISTORY
)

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

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun NightMelodyScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Keep an independent scroll position for each primary library destination.
    val libraryListStates = remember { AppDestination.entries.associateWith { LazyListState() } }
    val themePreferences = remember(context) {
        context.getSharedPreferences("night_melody_appearance", android.content.Context.MODE_PRIVATE)
    }
    var selectedThemeId by remember {
        mutableStateOf(themePreferences.getString("theme_id", "violet") ?: "violet")
    }
    var selectedWallpaperId by remember {
        mutableStateOf(themePreferences.getString("wallpaper_id", "aurora") ?: "aurora")
    }
    var selectedWallpaperPhotoUri by remember {
        mutableStateOf(themePreferences.getString("wallpaper_photo", null)?.let(Uri::parse))
    }
    var glassEffectEnabled by remember {
        mutableStateOf(themePreferences.getBoolean("glass_effect", true))
    }
    val wallpaperPhotoBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, key1 = selectedWallpaperPhotoUri) {
        value = loadTrackArtwork(context, selectedWallpaperPhotoUri)
    }
    val selectedWallpaper = remember(selectedWallpaperId) {
        ThemeWallpapers.firstOrNull { it.id == selectedWallpaperId } ?: ThemeWallpapers.first()
    }
    val selectedPalette = remember(selectedThemeId) {
        NightPalettes.firstOrNull { it.id == selectedThemeId } ?: NightPalettes.first()
    }
    val Night = selectedPalette.background
    val Panel = selectedPalette.surface
    val Violet = selectedPalette.primary
    val Gold = selectedPalette.secondary
    var tracks by remember { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var activeAudioSessionId by remember { mutableIntStateOf(0) }
    var currentTitle by remember { mutableStateOf(context.getString(R.string.ready_to_play)) }
    var currentArtist by remember { mutableStateOf(context.getString(R.string.app_name)) }
    var currentArtwork by remember { mutableStateOf<Uri?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(LibrarySortMode.TITLE) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(AppDestination.TRACKS) }
    var isNestedDetail by remember { mutableStateOf(false) }
    val collections = remember { LibraryCollections(context) }
    val followedArtistsStore = remember { FollowedArtistsStore(context) }
    var followedArtists by remember { mutableStateOf(followedArtistsStore.artists()) }
    val discoveryPreferences = remember(context) { context.getSharedPreferences("night_melody_discovery", android.content.Context.MODE_PRIVATE) }
    var artistDiscoveryEnabled by remember { mutableStateOf(discoveryPreferences.getBoolean("enabled", false)) }
    var discoveredTracks by remember { mutableStateOf(DiscoveredArtistTracksStore.load(context)) }
    val savedQueues = remember { SavedPlaybackQueues(context) }
    var savedQueueNames by remember { mutableStateOf(savedQueues.names()) }
    var newQueueName by remember { mutableStateOf("") }
    var savedQueueStatus by remember { mutableStateOf<String?>(null) }
    var favorites by remember { mutableStateOf(collections.favorites()) }
    var historyRevision by remember { mutableIntStateOf(0) }
    var currentPosition by remember { mutableFloatStateOf(0f) }
    var totalDuration by remember { mutableFloatStateOf(1f) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var currentTrackId by remember { mutableLongStateOf(-1L) }
    var artworkTargetTrackId by remember { mutableLongStateOf(-1L) }
    var artworkTargetAlbum by remember { mutableStateOf<Pair<String, String>?>(null) }
    var artworkRevision by remember { mutableIntStateOf(0) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var tagEditorUri by remember { mutableStateOf<Uri?>(null) }
    var tagEditorInitial by remember { mutableStateOf<AudioTagEditor.Edit?>(null) }
    var tagEditorSaving by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var showBackupImportConfirmation by remember { mutableStateOf(false) }
    var sleepMinutes by remember { mutableIntStateOf(30) }
    val sleepTimer = remember { SleepTimer { controller?.pause() } }

    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE
    var lastPermissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }

    suspend fun scan() {
        if (isScanning) return
        isScanning = true
        try {
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                tracks = emptyList()
                playbackError = context.getString(R.string.permission_missing)
                return
            }
            val loadedTracks = withContext(Dispatchers.IO) { MusicRepository(context).loadTracks() }
            tracks = loadedTracks
            playbackError = null
        } catch (cancelled: CancellationException) {
            // Cancellation is control flow; never turn it into a visible scan failure.
            throw cancelled
        } catch (error: SecurityException) {
            tracks = emptyList()
            playbackError = context.getString(R.string.permission_revoked)
        } catch (error: Exception) {
            Log.e("NightMelodyLibrary", "Library scan failed", error)
            playbackError = context.getString(R.string.library_scan_failed)
        } finally {
            isScanning = false
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            backupStatus = if (AudioLibraryBackup.export(context, uri, collections)) {
                context.getString(R.string.backup_export_success)
            } else {
                context.getString(R.string.backup_operation_failed)
            }
        }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            backupStatus = if (AudioLibraryBackup.import(context, uri, collections)) {
                favorites = collections.favorites()
                context.getString(R.string.backup_import_success)
            } else {
                context.getString(R.string.backup_invalid_or_failed)
            }
        }
    }


    val tagEditorPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            val returnedFlags = result.data?.flags ?: 0
            val hasWriteGrant = returnedFlags and android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0
            if (!hasWriteGrant) {
                android.widget.Toast.makeText(context, context.getString(R.string.tag_write_permission_required), android.widget.Toast.LENGTH_LONG).show()
            } else {
                if (returnedFlags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION != 0) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                }
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                }
                scope.launch {
                    tagEditorSaving = true
                    try {
                        val initial = withContext(Dispatchers.IO) { AudioTagEditor.readContentUri(context, uri) }
                        tagEditorUri = uri
                        tagEditorInitial = initial
                    } catch (failure: Exception) {
                        Log.e("NightMelodyTags", "Unable to read selected audio tags", failure)
                        android.widget.Toast.makeText(context, context.getString(R.string.tag_save_failed), android.widget.Toast.LENGTH_LONG).show()
                    } finally {
                        tagEditorSaving = false
                    }
                }
            }
        }
    }
    val artworkPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (artworkTargetTrackId > 0L) {
                context.getSharedPreferences("night_melody_artwork", android.content.Context.MODE_PRIVATE)
                    .edit().putString("track_${artworkTargetTrackId}", uri.toString()).apply()
                if (artworkTargetTrackId == currentTrackId) currentArtwork = uri
            } else if (artworkTargetAlbum != null) {
                val (album, artist) = artworkTargetAlbum!!
                collections.setAlbumArtwork(album, artist, uri)
                artworkRevision++
            } else if (artworkTargetTrackId == -1L) {
                selectedWallpaperPhotoUri = uri
                themePreferences.edit().putString("wallpaper_photo", uri.toString()).apply()
            }
        }
        artworkTargetAlbum = null
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        lastPermissionGranted = granted
        if (granted) {
            scope.launch { scan() }
        } else {
            tracks = emptyList()
            playbackError = context.getString(R.string.permission_required)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* The worker safely skips notifications when permission is denied. */ }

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
                        playbackError = context.getString(R.string.permission_revoked)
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
        var disposed = false
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future: ListenableFuture<MediaController> =
            MediaController.Builder(context, token).buildAsync()
        future.addListener({
            if (disposed) return@addListener
            try {
                val connectedController = future.get()
                if (!disposed) {
                    controller = connectedController
                    playbackError = null
                }
            } catch (failure: Exception) {
                Log.e("NightMelodyPlayback", "MediaController connection failed", failure)
                if (!disposed) {
                    controller = null
                    playbackError = context.getString(R.string.controller_connect_failed)
                }
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            disposed = true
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
        val playbackPreferences = context.getSharedPreferences("night_melody_playback", android.content.Context.MODE_PRIVATE)
        activeAudioSessionId = playbackPreferences.getInt("audio_session_id", 0)
        val savedSpeed = playbackPreferences.getFloat("speed", 1f).coerceIn(0.5f, 2f)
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
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                activeAudioSessionId = audioSessionId
            }
            override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
                playbackSpeed = playbackParameters.speed
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Log.e("NightMelodyPlayback", "Media3 playback error code=${error.errorCode}", error)
                isPlaying = false
                playbackError = when (error.errorCode) {
                    androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FAILED,
                    androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> context.getString(R.string.unsupported_audio)
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> context.getString(R.string.file_missing)
                    else -> context.getString(R.string.playback_failed)
                }
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentTrackId = mediaItem?.mediaId?.toLongOrNull() ?: -1L
                if (currentTrackId > 0L) collections.recordPlay(currentTrackId)
            }
            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                currentTitle = mediaMetadata.title?.toString() ?: context.getString(R.string.queue_now_playing)
                currentArtist = mediaMetadata.artist?.toString() ?: context.getString(R.string.unknown_artist)
                currentArtwork = context.getSharedPreferences("night_melody_artwork", android.content.Context.MODE_PRIVATE)
                    .getString("track_${activeController?.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L}", null)?.let(Uri::parse)
                    ?: collections.albumArtwork(mediaMetadata.albumTitle?.toString().orEmpty(), mediaMetadata.artist?.toString().orEmpty())
                    ?: mediaMetadata.artworkUri
            }
        }
        activeController?.let { connected ->
            // Synchronize immediately when reconnecting to an already-running session;
            // listener callbacks alone only report future changes.
            isPlaying = connected.isPlaying
            currentTrackId = connected.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L
            connected.mediaMetadata.let { metadata ->
                currentTitle = metadata.title?.toString() ?: context.getString(R.string.queue_now_playing)
                currentArtist = metadata.artist?.toString() ?: context.getString(R.string.unknown_artist)
                currentArtwork = context.getSharedPreferences("night_melody_artwork", android.content.Context.MODE_PRIVATE)
                    .getString("track_${currentTrackId}", null)?.let(Uri::parse)
                        ?: collections.albumArtwork(metadata.albumTitle?.toString().orEmpty(), metadata.artist?.toString().orEmpty())
                        ?: metadata.artworkUri
            }
        }
        activeController?.addListener(listener)
        applySavedSpeedIfAvailable()
        onDispose { activeController?.removeListener(listener) }
    }

    DisposableEffect(sleepTimer) {
        onDispose { sleepTimer.cancel() }
    }

    val librarySource = remember(tracks, selectedTab, currentTrackId, collections, historyRevision) {
        if (selectedTab == AppDestination.HISTORY) {
            val byId = tracks.associateBy { it.id }
            collections.recentlyPlayed().mapNotNull { byId[it] }
        } else {
            tracks
        }
    }
    val historyCount = remember(historyRevision, collections) { collections.recentlyPlayed().size }
    val filtered = remember(librarySource, query, favoritesOnly, favorites, sortMode, collections, currentTrackId) {
        val playCounts = collections.playCounts()
        val recentOrder = collections.recentlyPlayed()
            .withIndex()
            .associate { entry -> entry.value to entry.index }
        filterAndSortTracks(
            source = librarySource,
            query = query,
            favoritesOnly = favoritesOnly,
            favoriteIds = favorites,
            sortMode = sortMode,
            playCounts = playCounts,
            recentOrder = recentOrder
        )
    }

    fun startPlayback(selectedTrack: MusicTrack, queueTracks: List<MusicTrack>) {
        val player = controller
        if (player == null) {
            playbackError = context.getString(R.string.engine_not_ready)
            return
        }
        val startIndex = queueTracks.indexOfFirst { it.id == selectedTrack.id }
        if (startIndex < 0) {
            playbackError = context.getString(R.string.track_not_in_queue)
            return
        }
        try {
            val queue = queueTracks.toMediaItems()
            playbackError = null
            player.setMediaItems(queue, startIndex, 0L)
            player.prepare()
            player.play()
            currentTitle = selectedTrack.title
            currentArtist = selectedTrack.artist
            currentArtwork = context.getSharedPreferences("night_melody_artwork", android.content.Context.MODE_PRIVATE)
                .getString("track_${selectedTrack.id}", null)?.let(Uri::parse)
                ?: collections.albumArtwork(selectedTrack.album, selectedTrack.artist)
                ?: selectedTrack.albumArtUri
            showNowPlaying = true
        } catch (failure: RuntimeException) {
            Log.e("NightMelodyPlayback", "Could not start selected track id=${selectedTrack.id}", failure)
            playbackError = context.getString(R.string.start_playback_failed)
        }
    }

    fun togglePlayback() {
        val player = controller
        if (player == null) {
            playbackError = context.getString(R.string.controller_not_ready)
            return
        }
        if (player.mediaItemCount == 0) {
            playbackError = context.getString(R.string.select_track_first)
            return
        }
        if (!player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)) {
            playbackError = context.getString(R.string.play_command_unavailable)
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
        }.onFailure { failure ->
            Log.e("NightMelodyPlayback", "Playback command failed", failure)
            playbackError = context.getString(R.string.play_command_failed)
        }
    }

    val libraryTabOrder = listOf(
        AppDestination.HOME, AppDestination.TRACKS, AppDestination.ALBUMS,
        AppDestination.ARTISTS, AppDestination.FOLDERS, AppDestination.HISTORY
    )
    val libraryTabs = libraryTabOrder.toSet()

    // A detail screen can leave composition when navigation changes. Clear its
    // chrome state here so a stale detail flag cannot hide the destination header
    // or bottom navigation after returning to another tab.
    LaunchedEffect(selectedTab) {
        isNestedDetail = false
        if (selectedTab == AppDestination.HOME) {
            discoveredTracks = DiscoveredArtistTracksStore.load(context)
        }
    }

    val backAction = resolveNavigationBackAction(
        showNowPlaying = showNowPlaying,
        showSearch = showSearch,
        isNestedDetail = isNestedDetail,
        isLibraryTab = selectedTab in libraryTabs
    )
    BackHandler(enabled = backAction != NavigationBackAction.NONE) {
        when (backAction) {
            NavigationBackAction.DISMISS_NOW_PLAYING -> showNowPlaying = false
            NavigationBackAction.DISMISS_SEARCH -> {
                showSearch = false
                query = ""
            }
            NavigationBackAction.POP_DETAIL -> isNestedDetail = false
            NavigationBackAction.RETURN_TO_TRACKS -> selectedTab = AppDestination.TRACKS
            NavigationBackAction.NONE -> Unit
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Night, surface = Panel, primary = Violet,
            secondary = Gold, onBackground = Color.White, onSurface = Color.White,
            onSurfaceVariant = Color(0xFFB9AFC8), secondaryContainer = Panel,
            primaryContainer = Violet.copy(alpha = 0.22f)
        )
    ) {
        Scaffold(
            modifier = Modifier.background(
                Brush.verticalGradient(listOf(selectedWallpaper.top, selectedWallpaper.bottom))
            ).drawBehind {
                wallpaperPhotoBitmap?.let { photo ->
                    drawImage(photo.asImageBitmap(), dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                }
            },
            containerColor = Color.Transparent,
            topBar = {
                if (!showNowPlaying && !isNestedDetail) {
                    if (selectedTab in libraryTabs) {
                        Surface(
                            color = Panel.copy(alpha = if (glassEffectEnabled) 0.70f else 0.98f),
                            tonalElevation = if (glassEffectEnabled) 2.dp else 8.dp,
                            shadowElevation = if (glassEffectEnabled) 10.dp else 6.dp,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Brush.horizontalGradient(
                                    listOf(
                                        Violet.copy(alpha = if (glassEffectEnabled) 0.58f else 0.20f),
                                        Gold.copy(alpha = if (glassEffectEnabled) 0.42f else 0.14f),
                                        Violet.copy(alpha = if (glassEffectEnabled) 0.24f else 0.12f)
                                    )
                                )
                            )
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)) {
                                Row(
                                    Modifier.fillMaxWidth().height(40.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("NIGHT MELODY", color = Gold, fontSize = 13.sp, letterSpacing = 1.25.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            stringResource(selectedTab.titleRes),
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { showSearch = !showSearch; if (!showSearch) query = "" }) {
                                        Icon(
                                            if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                            contentDescription = stringResource(R.string.search_placeholder),
                                            tint = Gold
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                                                scope.launch { scan() }
                                            } else permissionLauncher.launch(permission)
                                        },
                                        enabled = !isScanning
                                    ) {
                                        if (isScanning) CircularProgressIndicator(Modifier.size(18.dp), color = Gold, strokeWidth = 2.dp)
                                        else Icon(Icons.Default.Refresh, stringResource(R.string.refresh_library), tint = Color.White)
                                    }
                                    IconButton(onClick = { selectedTab = AppDestination.SETTINGS; showSearch = false }) {
                                        Icon(Icons.Default.Settings, stringResource(R.string.settings), tint = Color.White)
                                    }
                                }
                                ScrollableTabRow(
                                    selectedTabIndex = libraryTabOrder.indexOf(selectedTab).coerceAtLeast(0),
                                    modifier = Modifier.fillMaxWidth().height(38.dp),
                                    edgePadding = 0.dp,
                                    containerColor = Color.Transparent,
                                    contentColor = Gold,
                                    divider = {}
                                ) {
                                    libraryTabOrder.forEach { destination ->
                                        Tab(
                                            selected = selectedTab == destination,
                                            onClick = { selectedTab = destination; showSearch = false; query = "" },
                                            text = {
                                                Text(
                                                    stringResource(destination.titleRes),
                                                    maxLines = 1,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selectedTab == destination) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            selectedContentColor = Gold,
                                            unselectedContentColor = Color.White.copy(alpha = 0.72f)
                                        )
                                    }
                                }
                                if (showSearch) {
                                    Spacer(Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        placeholder = { Text(stringResource(R.string.search_placeholder)) },
                                        leadingIcon = { Icon(Icons.Default.Search, null, tint = Violet) },
                                        trailingIcon = {
                                            IconButton(onClick = { query = "" }) {
                                                Icon(Icons.Default.Close, null, tint = Color.Gray)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(color = Panel.copy(alpha = 0.94f), tonalElevation = 8.dp) {
                            Row(
                                Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { selectedTab = AppDestination.TRACKS; showSearch = false }) {
                                    Icon(Icons.Default.ArrowBack, stringResource(R.string.back), tint = Gold)
                                }
                                Text(
                                    stringResource(selectedTab.titleRes),
                                    modifier = Modifier.weight(1f),
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                when (selectedTab) {
                                    AppDestination.SETTINGS -> Icon(Icons.Default.Tune, null, tint = Violet)
                                    AppDestination.LYRICS -> Icon(Icons.Default.MusicNote, null, tint = Violet)
                                    AppDestination.BROWSER -> Icon(Icons.Default.Language, null, tint = Violet)
                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!showNowPlaying && selectedTab in libraryTabs && !isNestedDetail) {
                    Column(
                        Modifier
                            .background(Panel.copy(alpha = if (glassEffectEnabled) 0.74f else 0.98f))
                            .drawBehind {
                                val accentBrush = Brush.horizontalGradient(
                                    listOf(
                                        Violet.copy(alpha = if (glassEffectEnabled) 0.78f else 0.30f),
                                        Gold.copy(alpha = if (glassEffectEnabled) 0.62f else 0.22f),
                                        Violet.copy(alpha = if (glassEffectEnabled) 0.28f else 0.14f)
                                    )
                                )
                                drawLine(
                                    brush = accentBrush,
                                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                                    end = androidx.compose.ui.geometry.Offset(size.width, 0f),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(56.dp).clickable { showNowPlaying = true }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TrackArtwork(currentArtwork, Modifier.size(40.dp), RoundedCornerShape(10.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(currentTitle, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(currentArtist, color = Gold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                            }
                            IconButton(onClick = { controller?.seekToPreviousMediaItem() }) {
                                Icon(Icons.Default.SkipPrevious, null, tint = Color.White)
                            }
                            IconButton(onClick = { togglePlayback() }) {
                                Icon(if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled,
                                    null, tint = Gold, modifier = Modifier.size(32.dp))
                            }
                            IconButton(onClick = { controller?.seekToNextMediaItem() }) {
                                Icon(Icons.Default.SkipNext, null, tint = Color.White)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (currentPosition / totalDuration.coerceAtLeast(1f)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                            color = Violet,
                            trackColor = Panel
                        )
                        NavigationBar(
                            modifier = Modifier.height(56.dp),
                            containerColor = Panel.copy(alpha = 0.98f),
                            tonalElevation = 8.dp
                        ) {
                            primaryNavigationDestinations.forEach { tab ->
                                val tabIcon = when (tab) {
                                    AppDestination.HOME -> Icons.Default.Home
                                    AppDestination.TRACKS -> Icons.Default.LibraryMusic
                                    AppDestination.ALBUMS -> Icons.Default.Album
                                    AppDestination.ARTISTS -> Icons.Default.People
                                    AppDestination.FOLDERS -> Icons.Default.Folder
                                    AppDestination.HISTORY -> Icons.Default.History
                                    else -> Icons.Default.MusicNote
                                }
                                NavigationBarItem(
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab; showNowPlaying = false; showSearch = false; query = "" },
                                    icon = { Icon(tabIcon, contentDescription = stringResource(tab.titleRes)) },
                                    label = { Text(stringResource(tab.titleRes), fontSize = 9.sp, maxLines = 1) },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Gold,
                                        selectedTextColor = Gold,
                                        indicatorColor = Violet.copy(alpha = 0.22f),
                                        unselectedIconColor = Color(0xFF9E91B0),
                                        unselectedTextColor = Color(0xFF9E91B0)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)
                    .pointerInput(selectedTab, showNowPlaying, isNestedDetail) {
                        if (!showNowPlaying && !isNestedDetail && selectedTab in libraryTabs) {
                            var horizontalDistance = 0f
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { _, amount -> horizontalDistance += amount },
                                onDragEnd = {
                                    val current = libraryTabOrder.indexOf(selectedTab)
                                    if (horizontalDistance < -72f && current < libraryTabOrder.lastIndex) selectedTab = libraryTabOrder[current + 1]
                                    else if (horizontalDistance > 72f && current > 0) selectedTab = libraryTabOrder[current - 1]
                                    horizontalDistance = 0f
                                },
                                onDragCancel = { horizontalDistance = 0f }
                            )
                        }
                    }
            ) {
                if (!showNowPlaying && selectedTab in libraryTabs && !isNestedDetail) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(selectedTab.headingRes),
                        modifier = Modifier.weight(1f),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${tracks.size} " + stringResource(R.string.track_count_label),
                        color = Color(0xFFB9AFC8),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                }
                if (!showNowPlaying && selectedTab in listOf(AppDestination.HOME, AppDestination.TRACKS)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = !favoritesOnly,
                            onClick = { favoritesOnly = false },
                            label = { Text(stringResource(R.string.filter_all)) },
                            leadingIcon = { Icon(Icons.Default.LibraryMusic, null, modifier = Modifier.size(16.dp)) }
                        )
                        Spacer(Modifier.width(8.dp))
                        FilterChip(
                            selected = favoritesOnly,
                            onClick = { favoritesOnly = !favoritesOnly },
                            label = { Text(stringResource(R.string.favorites)) },
                            leadingIcon = { Icon(Icons.Default.Favorite, null, modifier = Modifier.size(16.dp)) }
                        )
                        Spacer(Modifier.weight(1f))
                        Box {
                            TextButton(onClick = { sortMenuExpanded = true }) {
                                Icon(Icons.Default.Sort, null, tint = Gold)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(sortMode.labelRes), color = Gold)
                                Icon(Icons.Default.ArrowDropDown, null, tint = Gold)
                            }
                            DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                                LibrarySortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(mode.labelRes)) },
                                        onClick = { sortMode = mode; sortMenuExpanded = false }
                                    )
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
                            TextButton(onClick = { playbackError = null; controller?.let { it.prepare(); it.play() } }) { Text(stringResource(R.string.retry), color = Gold) }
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
                        audioSessionId = activeAudioSessionId,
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
                        onChooseArtwork = {
                            if (currentTrackId > 0L) {
                                artworkTargetAlbum = null
                                artworkTargetTrackId = currentTrackId
                                artworkPickerLauncher.launch(arrayOf("image/*"))
                            }
                        },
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
                } else if (selectedTab == AppDestination.SETTINGS) {
                    ResponsiveSettingsScreen(
                        selectedThemeId = selectedThemeId,
                        onThemeSelected = { themeId ->
                            selectedThemeId = themeId
                            themePreferences.edit().putString("theme_id", themeId).apply()
                        },
                        selectedWallpaperId = selectedWallpaperId,
                        glassEffectEnabled = glassEffectEnabled,
                        onGlassEffectChanged = { enabled ->
                            glassEffectEnabled = enabled
                            themePreferences.edit().putBoolean("glass_effect", enabled).apply()
                        },
                        onWallpaperSelected = { wallpaperId ->
                            selectedWallpaperId = wallpaperId
                            selectedWallpaperPhotoUri = null
                            themePreferences.edit().putString("wallpaper_id", wallpaperId).remove("wallpaper_photo").apply()
                        },
                        onSetSleepTimer = { showSleepTimer = true },
                        onPickWallpaperPhoto = {
                            artworkTargetAlbum = null
                            artworkTargetTrackId = -1L
                            artworkPickerLauncher.launch(arrayOf("image/*"))
                        },
                        onExportBackup = { backupExportLauncher.launch("night-melody-library-backup.json") },
                        onImportBackup = { showBackupImportConfirmation = true },
                        backupStatus = backupStatus,
                        artistDiscoveryEnabled = artistDiscoveryEnabled,
                        onArtistDiscoveryEnabledChange = { enabled ->
                            artistDiscoveryEnabled = enabled
                            discoveryPreferences.edit().putBoolean("enabled", enabled).apply()
                            val workManager = WorkManager.getInstance(context)
                            if (enabled) {
                                if (Build.VERSION.SDK_INT >= 33 &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                val discoveryConstraints = Constraints.Builder()
                                    .setRequiredNetworkType(NetworkType.CONNECTED)
                                    .build()
                                val periodic = PeriodicWorkRequestBuilder<ArtistDiscoveryWorker>(24, TimeUnit.HOURS)
                                    .setConstraints(discoveryConstraints)
                                    .build()
                                workManager.enqueueUniquePeriodicWork(
                                    ArtistDiscoveryWorker.UNIQUE_WORK_NAME,
                                    ExistingPeriodicWorkPolicy.UPDATE,
                                    periodic
                                )
                                workManager.enqueue(
                                    OneTimeWorkRequestBuilder<ArtistDiscoveryWorker>()
                                        .setConstraints(discoveryConstraints)
                                        .build()
                                )
                            } else {
                                workManager.cancelUniqueWork(ArtistDiscoveryWorker.UNIQUE_WORK_NAME)
                            }
                        }
                    )
                } else if (selectedTab == AppDestination.LYRICS) {
                    LyricsScreen(trackId = currentTrackId, positionMs = currentPosition.toLong(), modifier = Modifier.weight(1f))
                } else if (selectedTab == AppDestination.BROWSER) {
                    BrowserScreen(Modifier.weight(1f), tracks = tracks, favoriteTrackIds = favorites)
                } else if (selectedTab == AppDestination.PLAYLISTS) {
                    PlaylistsScreen(tracks = tracks, collections = collections, onPlay = { selectedTrack ->
                        startPlayback(selectedTrack, tracks)
                    }, onDetailChanged = { isNestedDetail = it })
                } else if (selectedTab == AppDestination.ALBUMS ||
                    selectedTab == AppDestination.ARTISTS ||
                    selectedTab == AppDestination.FOLDERS
                ) {
                    LibraryGroupsScreen(
                        destination = selectedTab,
                        tracks = filtered,
                        onPlay = { selectedTrack, groupTracks -> startPlayback(selectedTrack, groupTracks) },
                        modifier = Modifier.weight(1f),
                        collections = collections,
                        artworkRevision = artworkRevision,
                        onChooseAlbumArtwork = { album, artist ->
                            artworkTargetAlbum = album to artist
                            artworkTargetTrackId = 0L
                            artworkPickerLauncher.launch(arrayOf("image/*"))
                        },
                        onDetailChanged = { isNestedDetail = it },
                        followedArtists = followedArtists,
                        onToggleFollowArtist = { artist ->
                            val currentlyFollowed = followedArtistsStore.isFollowed(artist)
                            followedArtists = followedArtistsStore.setFollowed(artist, !currentlyFollowed)
                        }
                    )
                } else if (tracks.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.LibraryMusic, null, tint = Violet, modifier = Modifier.size(58.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(stringResource(R.string.no_tracks), color = Color.White, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.grant_music_permission), color = Color.Gray, fontSize = 12.sp)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = {
                                if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                                    scope.launch { scan() }
                                } else permissionLauncher.launch(permission)
                            }) { Text(stringResource(R.string.scan_library)) }
                        }
                    }
                } else {
                    LazyColumn(
                        state = libraryListStates.getValue(selectedTab),
                        contentPadding = PaddingValues(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedTab == AppDestination.HISTORY) {
                            item(key = "history_controls") {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        stringResource(R.string.history_tracks_count, historyCount),
                                        color = Color(0xFFB9AFC8),
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            collections.clearHistory()
                                            historyRevision++
                                        },
                                        enabled = historyCount > 0
                                    ) {
                                        Text(stringResource(R.string.clear_history))
                                    }
                                }
                            }
                        }
                        if (selectedTab == AppDestination.HOME) {
                            item(key = "artist_discovery_header") {
                                Card(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = 0.92f))
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Violet)
                                            Spacer(Modifier.width(9.dp))
                                            Text(
                                                stringResource(R.string.discovered_tracks_title),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = {
                                                discoveredTracks = DiscoveredArtistTracksStore.load(context)
                                            }) { Text(stringResource(R.string.discovery_refresh)) }
                                        }
                                        Text(
                                            if (artistDiscoveryEnabled) stringResource(R.string.discovered_tracks_auto_enabled)
                                            else stringResource(R.string.discovered_tracks_auto_disabled),
                                            color = Color(0xFFB9AFC8),
                                            fontSize = 12.sp
                                        )
                                        if (discoveredTracks.isEmpty()) {
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                stringResource(R.string.discovered_tracks_empty),
                                                color = Color(0xFFB9AFC8),
                                                fontSize = 13.sp
                                            )
                                        } else {
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                stringResource(R.string.discovered_tracks_count, discoveredTracks.size),
                                                color = Gold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                            items(
                                discoveredTracks,
                                key = { track -> "discovered_${MusicTextNormalizer.normalize(track.artist)}_${MusicTextNormalizer.normalize(track.title)}_${MusicTextNormalizer.normalize(track.album)}" }
                            ) { track ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        runCatching {
                                            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(track.storeUrl)))
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Panel.copy(alpha = 0.88f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.MusicNote, contentDescription = null, tint = Violet, modifier = Modifier.size(34.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(track.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                            Text(track.artist, color = Gold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                            if (track.album.isNotBlank()) Text(track.album, color = Color(0xFFB9AFC8), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp)
                                        }
                                        Icon(Icons.Default.OpenInNew, contentDescription = stringResource(R.string.open_music_catalog), tint = Color(0xFFB9AFC8))
                                    }
                                }
                            }
                        }
                        items(filtered, key = { it.id }) { track ->
                            TrackRow(
                                track = track,
                                isFavorite = track.id in favorites,
                                onClick = { startPlayback(track, filtered) },
                                onFavoriteClick = {
                                    collections.setFavorite(track.id, track.id !in favorites)
                                    favorites = collections.favorites()
                                },
                                onEditTagsClick = {
                                    val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                                        addCategory(android.content.Intent.CATEGORY_OPENABLE)
                                        type = "audio/*"
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                                            android.content.Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                                        putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, track.uri)
                                    }
                                    tagEditorPicker.launch(intent)
                                }
                            )
                        }
                    }
                }
            }
        }
        if (tagEditorInitial != null && tagEditorUri != null) {
            AudioTagEditorDialog(
                initial = tagEditorInitial!!,
                saving = tagEditorSaving,
                onDismiss = {
                    if (!tagEditorSaving) {
                        tagEditorInitial = null
                        tagEditorUri = null
                    }
                },
                onSave = { edited ->
                    val uri = tagEditorUri
                    if (uri != null && !tagEditorSaving) {
                        scope.launch {
                            tagEditorSaving = true
                            try {
                                withContext(Dispatchers.IO) {
                                    AudioTagEditor.updateContentUri(context, uri, edited)
                                }
                                android.widget.Toast.makeText(context, context.getString(R.string.tag_save_success), android.widget.Toast.LENGTH_SHORT).show()
                                tagEditorInitial = null
                                tagEditorUri = null
                                scan()
                            } catch (failure: Exception) {
                                Log.e("NightMelodyTags", "Unable to write audio tags", failure)
                                android.widget.Toast.makeText(context, context.getString(R.string.tag_save_failed), android.widget.Toast.LENGTH_LONG).show()
                            } finally {
                                tagEditorSaving = false
                            }
                        }
                    }
                }
            )
        }
        if (showQueueDialog) {
            AlertDialog(
                onDismissRequest = { showQueueDialog = false },
                title = { Text(stringResource(R.string.queue)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newQueueName,
                                onValueChange = { newQueueName = it.take(48) },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                label = { Text(stringResource(R.string.queue_name)) }
                            )
                            Spacer(Modifier.width(7.dp))
                            Button(onClick = {
                                val active = controller
                                savedQueueStatus = if (active != null && savedQueues.save(newQueueName, active)) {
                                    savedQueueNames = savedQueues.names()
                                    newQueueName = ""
                                    context.getString(R.string.queue_saved)
                                } else context.getString(R.string.queue_save_failed)
                            }, enabled = newQueueName.isNotBlank() && (controller?.mediaItemCount ?: 0) > 0) {
                                Text(stringResource(R.string.save_queue))
                            }
                        }
                        Text(stringResource(R.string.saved_queues), style = MaterialTheme.typography.titleSmall)
                        if (savedQueueNames.isEmpty()) {
                            Text(stringResource(R.string.no_saved_queues), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            LazyColumn(Modifier.heightIn(max = 150.dp)) {
                                items(savedQueueNames, key = { it }) { queueName ->
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(queueName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        TextButton(onClick = {
                                            val active = controller
                                            savedQueueStatus = if (active != null && savedQueues.restore(queueName, active)) {
                                                context.getString(R.string.queue_restored)
                                            } else context.getString(R.string.queue_restore_failed)
                                        }) { Text(stringResource(R.string.load_queue)) }
                                        IconButton(onClick = {
                                            savedQueues.delete(queueName)
                                            savedQueueNames = savedQueues.names()
                                        }) { Icon(Icons.Default.Delete, stringResource(R.string.delete_saved_queue), tint = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                        savedQueueStatus?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                        Divider()
                        val player = controller
                        if (player == null || player.mediaItemCount == 0) {
                            Text(stringResource(R.string.queue_empty))
                        } else {
                            LazyColumn(Modifier.heightIn(max = 230.dp)) {
                                items((0 until player.mediaItemCount).toList(), key = { i -> player.getMediaItemAt(i).mediaId + "_" + i }) { index ->
                                    val item = player.getMediaItemAt(index)
                                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(item.mediaMetadata.title?.toString() ?: stringResource(R.string.untitled_track), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (index == player.currentMediaItemIndex) context.getString(R.string.queue_now_playing) else context.getString(R.string.queue_position, index + 1), color = if (index == player.currentMediaItemIndex) Gold else Color.Gray, fontSize = 11.sp)
                                        }
                                        IconButton(onClick = { if (index > 0) player.moveMediaItem(index, index - 1) }, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.move_up)) }
                                        IconButton(onClick = { if (index < player.mediaItemCount - 1) player.moveMediaItem(index, index + 1) }, enabled = index < player.mediaItemCount - 1) { Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.move_down)) }
                                        IconButton(onClick = { player.removeMediaItem(index) }) { Icon(Icons.Default.Close, stringResource(R.string.delete), tint = MaterialTheme.colorScheme.error) }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showQueueDialog = false }) { Text(stringResource(R.string.close)) } },
                dismissButton = { TextButton(onClick = { controller?.clearMediaItems(); showQueueDialog = false }) { Text(stringResource(R.string.clear_queue)) } }
            )
        }
        if (showBackupImportConfirmation) {
            AlertDialog(
                onDismissRequest = { showBackupImportConfirmation = false },
                title = { Text(stringResource(R.string.import_backup)) },
                text = { Text(stringResource(R.string.backup_import_confirmation)) },
                confirmButton = {
                    TextButton(onClick = {
                        showBackupImportConfirmation = false
                        backupImportLauncher.launch(arrayOf("application/json", "text/*"))
                    }) { Text(stringResource(R.string.continue_action)) }
                },
                dismissButton = {
                    TextButton(onClick = { showBackupImportConfirmation = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        }
        if (showSleepTimer) {
            AlertDialog(
                onDismissRequest = { showSleepTimer = false },
                title = { Text(stringResource(R.string.sleep_timer)) },
                text = {
                    Column {
                        Text(stringResource(R.string.sleep_duration_until_stop))
                        listOf(15, 30, 45, 60, 90).forEach { minutes ->
                            Row(
                                Modifier.fillMaxWidth().clickable { sleepMinutes = minutes }.padding(7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(selected = sleepMinutes == minutes, onClick = { sleepMinutes = minutes })
                                Text(stringResource(R.string.minutes_format, minutes))
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { sleepTimer.start(sleepMinutes); showSleepTimer = false }) { Text(stringResource(R.string.start)) }
                },
                dismissButton = {
                    TextButton(onClick = { sleepTimer.cancel(); showSleepTimer = false }) { Text(stringResource(R.string.cancel_timer)) }
                }
            )
        }
    }
}