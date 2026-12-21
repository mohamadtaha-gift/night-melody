package com.nightmelody.pro

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.audiofx.Visualizer
import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PauseCircleFilled
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.media3.common.Player
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    title: String,
    artist: String,
    artworkUri: Uri?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffle: Boolean,
    repeatMode: Int,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    onBack: () -> Unit,
    onChooseArtwork: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    audioSessionId: Int = 0
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = artworkUri) {
        value = loadTrackArtwork(context, artworkUri)
    }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    var equalizerSheetOpen by remember { mutableStateOf(false) }
    var visualizerExpanded by remember { mutableStateOf(false) }
    var visualizerLevels by remember { mutableStateOf(List(32) { 0f }) }
    var visualizerPermissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val visualizerPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        visualizerPermissionGranted = granted
        visualizerExpanded = granted
    }
    DisposableEffect(audioSessionId, visualizerExpanded, visualizerPermissionGranted) {
        if (!visualizerExpanded || !visualizerPermissionGranted || audioSessionId <= 0) {
            onDispose { visualizerLevels = List(32) { 0f } }
        } else {
            var visualizer: Visualizer? = null
            val mainHandler = Handler(Looper.getMainLooper())
            try {
                visualizer = Visualizer(audioSessionId).apply {
                    val captureRange = Visualizer.getCaptureSizeRange()
                    val captureSize = visualizerCaptureSize(captureRange)
                        ?: throw IllegalStateException("No valid visualizer capture size")
                    setCaptureSize(captureSize)
                    setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            effect: Visualizer,
                            waveform: ByteArray,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            effect: Visualizer,
                            fft: ByteArray,
                            samplingRate: Int
                        ) {
                            val levels = visualizerFftToBars(fft)
                            mainHandler.post { visualizerLevels = levels }
                        }
                    }, (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(1), false, true)
                    enabled = true
                }
            } catch (_: RuntimeException) {
                runCatching { visualizer?.release() }
                visualizer = null
                visualizerExpanded = false
            }
            onDispose {
                runCatching { visualizer?.enabled = false }
                runCatching { visualizer?.release() }
                mainHandler.removeCallbacksAndMessages(null)
            }
        }
    }
    var seekPosition by remember { mutableFloatStateOf(positionMs.toFloat()) }
    var isSeeking by remember { mutableStateOf(false) }
    LaunchedEffect(positionMs, isSeeking) {
        if (!isSeeking) seekPosition = positionMs.toFloat()
    }
    val displayedPosition = if (isSeeking) seekPosition.toLong() else positionMs
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                rotation.animateTo(360f, tween(12_000, easing = LinearEasing))
                rotation.snapTo(0f)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compactLayout = maxHeight < 620.dp || maxWidth < 360.dp
        val wideLayout = maxWidth >= 720.dp
        val discLimit = if (wideLayout) 360.dp else 280.dp
        val discSize = minOf(
            maxHeight * when {
                compactLayout -> 0.25f
                wideLayout -> 0.42f
                else -> 0.34f
            },
            (maxWidth - if (wideLayout) 180.dp else 60.dp).coerceAtLeast(96.dp)
        ).coerceIn(96.dp, discLimit)
        Column(
        Modifier.fillMaxSize()
            .widthIn(max = if (wideLayout) 1080.dp else maxWidth)
            .align(Alignment.Center)
            .background(
            Brush.verticalGradient(listOf(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.background))
        ).padding(horizontal = when { wideLayout -> 56.dp; compactLayout -> 12.dp; else -> 22.dp }),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, stringResource(R.string.back), tint = androidx.compose.ui.graphics.Color.White) }
            Spacer(Modifier.weight(1f))
            Text("NOW PLAYING", color = MaterialTheme.colorScheme.secondary, letterSpacing = 2.sp, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onChooseArtwork) { Icon(Icons.Default.Image, stringResource(R.string.album_artwork), tint = MaterialTheme.colorScheme.secondary) }
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(discSize + 36.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f),
                            androidx.compose.ui.graphics.Color.Transparent
                        )
                    ),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(discSize).graphicsLayer { rotationZ = rotation.value }
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(androidx.compose.ui.graphics.Color(0xFF39333F), androidx.compose.ui.graphics.Color(0xFF08070B))))
                    .border(2.dp, androidx.compose.ui.graphics.Color(0xFF4B4650), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                repeat(7) { index ->
                    Box(
                        Modifier.fillMaxSize((0.96f - index * 0.105f).coerceAtLeast(0.28f))
                            .border(1.dp, androidx.compose.ui.graphics.Color(0x337E7885), CircleShape)
                    )
                }
                Box(
                    Modifier.size(discSize * 0.56f).clip(CircleShape)
                        .border(2.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.72f), CircleShape)
                        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(bitmap!!.asImageBitmap(), contentDescription = stringResource(R.string.album_artwork), modifier = Modifier.fillMaxSize().clip(CircleShape))
                    } else {
                        Text("NM", color = MaterialTheme.colorScheme.background, fontSize = if (compactLayout) 23.sp else 34.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Box(Modifier.size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
            val tonearmAccent = MaterialTheme.colorScheme.secondary
            Canvas(Modifier.fillMaxSize()) {
                val pivot = Offset(size.width * 0.86f, size.height * 0.10f)
                val stylus = Offset(size.width * 0.72f, size.height * 0.39f)
                drawLine(
                    color = androidx.compose.ui.graphics.Color(0xFFD8C9A6),
                    start = pivot,
                    end = stylus,
                    strokeWidth = 8.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = androidx.compose.ui.graphics.Color(0xFF75658D),
                    start = pivot,
                    end = stylus,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(tonearmAccent, radius = 10.dp.toPx(), center = pivot)
                drawCircle(androidx.compose.ui.graphics.Color(0xFF5A4A70), radius = 4.dp.toPx(), center = pivot)
                drawCircle(tonearmAccent, radius = 4.dp.toPx(), center = stylus)
            }
        }
        Spacer(Modifier.weight(1f))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.42f))
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    RoundedCornerShape(20.dp)
                )
                .padding(horizontal = 16.dp, vertical = if (compactLayout) 9.dp else 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = if (compactLayout) 19.sp else 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                artist,
                color = MaterialTheme.colorScheme.secondary,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(if (compactLayout) 8.dp else 20.dp))
        Slider(
            value = (if (isSeeking) seekPosition else positionMs.toFloat())
                .coerceIn(0f, durationMs.coerceAtLeast(1L).toFloat()),
            onValueChange = {
                seekPosition = it
                isSeeking = true
            },
            onValueChangeFinished = {
                onSeek(seekPosition.toLong())
                isSeeking = false
            },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.secondary, activeTrackColor = MaterialTheme.colorScheme.primary)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(displayedPosition), color = androidx.compose.ui.graphics.Color.Gray, fontSize = 11.sp)
            Text(formatTime(durationMs), color = androidx.compose.ui.graphics.Color.Gray, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { equalizerSheetOpen = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary), border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0xFF70538E))) {
                Text(stringResource(R.string.equalizer_profile), fontWeight = FontWeight.SemiBold)
            }
            Box {
                TextButton(onClick = { speedMenuExpanded = true }) {
                    Text(stringResource(R.string.playback_speed, formatPlaybackSpeed(speed)), color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                }
                DropdownMenu(expanded = speedMenuExpanded, onDismissRequest = { speedMenuExpanded = false }) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { option ->
                        DropdownMenuItem(
                            text = { Text("${formatPlaybackSpeed(option)}×", color = if (option == speed) MaterialTheme.colorScheme.secondary else androidx.compose.ui.graphics.Color.White) },
                            onClick = { onSpeedChange(option); speedMenuExpanded = false }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = {
                if (visualizerPermissionGranted) visualizerExpanded = !visualizerExpanded
                else visualizerPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            enabled = audioSessionId > 0,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary)
        ) { Text(stringResource(R.string.audio_visualizer)) }
        if (visualizerExpanded && visualizerPermissionGranted) {
            val visualizerColor = MaterialTheme.colorScheme.secondary
            Canvas(Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp, vertical = 4.dp)) {
                val count = visualizerLevels.size.coerceAtLeast(1)
                val slot = size.width / count
                val barWidth = slot * 0.62f
                visualizerLevels.forEachIndexed { index, level ->
                    val barHeight = (level.coerceIn(0f, 1f) * size.height).coerceAtLeast(2.dp.toPx())
                    drawRoundRect(
                        color = visualizerColor,
                        topLeft = Offset(index * slot + (slot - barWidth) / 2f, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onShuffle,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (shuffle) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                        else androidx.compose.ui.graphics.Color.Transparent
                    )
            ) {
                Icon(
                    Icons.Default.Shuffle,
                    stringResource(R.string.shuffle),
                    tint = if (shuffle) MaterialTheme.colorScheme.secondary else androidx.compose.ui.graphics.Color.Gray
                )
            }
            IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, stringResource(R.string.previous_track), tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(34.dp)) }
            IconButton(onClick = onPlayPause) {
                Icon(if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled, stringResource(R.string.play_pause), tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(68.dp))
            }
            IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, stringResource(R.string.next_track), tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(34.dp)) }
            IconButton(
                onClick = onRepeat,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                        else androidx.compose.ui.graphics.Color.Transparent
                    )
            ) {
                Icon(
                    if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                    stringResource(R.string.repeat),
                    tint = if (repeatMode == Player.REPEAT_MODE_OFF) androidx.compose.ui.graphics.Color.Gray else MaterialTheme.colorScheme.secondary
                )
            }
        }
        Spacer(Modifier.height(if (compactLayout) 8.dp else if (wideLayout) 18.dp else 34.dp))
        }
    }
    if (equalizerSheetOpen) {
        ModalBottomSheet(onDismissRequest = { equalizerSheetOpen = false }, containerColor = MaterialTheme.colorScheme.surface, contentColor = androidx.compose.ui.graphics.Color.White, dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.secondary) }) {
            AudioTuningScreen(Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        }
    }
}