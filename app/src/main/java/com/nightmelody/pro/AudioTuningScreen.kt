package com.nightmelody.pro

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val bandNameRes = listOf(R.string.band_sub_bass, R.string.band_bass, R.string.band_mid, R.string.band_clarity, R.string.band_air)

private fun presetNameRes(preset: String): Int = when (preset) {
    "Bass" -> R.string.preset_bass
    "Vocal" -> R.string.preset_vocal
    "Classical" -> R.string.preset_classical
    "Jazz" -> R.string.preset_jazz
    "Custom" -> R.string.preset_custom
    else -> R.string.preset_flat
}

private val equalizerPresetCurves = mapOf(
    "Flat" to listOf(0, 0, 0, 0, 0),
    "Bass" to listOf(6, 4, 1, -1, -2),
    "Vocal" to listOf(-2, 0, 4, 3, 0),
    "Classical" to listOf(4, 2, 0, 2, 4),
    "Jazz" to listOf(3, 1, -1, 2, 4)
)

@Composable
private fun VerticalEqualizerBand(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val animatedValue = androidx.compose.animation.core.animateFloatAsState(
        targetValue = value.coerceIn(-1500f, 1500f),
        animationSpec = androidx.compose.animation.core.spring(
            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow,
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy
        ),
        label = "equalizer-band-thumb"
    ).value
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text("%+.1f".format(value / 100f), color = accent, fontSize = 11.sp, maxLines = 1)
        Canvas(
            Modifier
                .width(38.dp)
                .height(142.dp)
                .clip(RoundedCornerShape(18.dp))
                .pointerInput(Unit) {
                    detectTapGestures { point ->
                        val normalized = (1f - point.y / size.height).coerceIn(0f, 1f)
                        onValueChange(-1500f + normalized * 3000f)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val normalized = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                        onValueChange(-1500f + normalized * 3000f)
                    }
                }
                .semantics {
                    contentDescription = label
                    progressBarRangeInfo = ProgressBarRangeInfo(value, -1500f..1500f)
                    setProgress { target ->
                        onValueChange(target.coerceIn(-1500f, 1500f))
                        true
                    }
                }
        ) {
            val centerY = size.height / 2f
            val trackWidth = 7.dp.toPx()
            val trackLeft = (size.width - trackWidth) / 2f
            drawRoundRect(
                color = onSurface.copy(alpha = 0.13f),
                topLeft = Offset(trackLeft, 0f),
                size = Size(trackWidth, size.height),
                cornerRadius = CornerRadius(trackWidth)
            )
            val zeroY = centerY
            val valueY = centerY - (animatedValue / 1500f).coerceIn(-1f, 1f) * (centerY - 12.dp.toPx())
            val top = minOf(zeroY, valueY)
            val height = kotlin.math.abs(zeroY - valueY).coerceAtLeast(3.dp.toPx())
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(accent, primary)),
                topLeft = Offset(trackLeft - 1.dp.toPx(), top),
                size = Size(trackWidth + 2.dp.toPx(), height),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
            drawLine(
                color = onSurface.copy(alpha = 0.42f),
                start = Offset(trackLeft - 5.dp.toPx(), centerY),
                end = Offset(trackLeft + trackWidth + 5.dp.toPx(), centerY),
                strokeWidth = 1.dp.toPx()
            )
            // Soft halo + compact rounded-rect thumb for a tactile hardware-EQ feel.
            drawCircle(
                color = accent.copy(alpha = 0.22f),
                radius = 13.dp.toPx(),
                center = Offset(size.width / 2f, valueY)
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(size.width / 2f - 8.dp.toPx(), valueY - 11.dp.toPx()),
                size = Size(16.dp.toPx(), 22.dp.toPx()),
                cornerRadius = CornerRadius(7.dp.toPx())
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.92f),
                topLeft = Offset(size.width / 2f - 5.dp.toPx(), valueY - 7.dp.toPx()),
                size = Size(10.dp.toPx(), 14.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
        }
        Text(label, color = MaterialTheme.colorScheme.onSurface, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun EqualizerCurvePreview(values: List<Float>, modifier: Modifier = Modifier) {
    val animated = List(5) { index ->
        androidx.compose.animation.core.animateFloatAsState(
            targetValue = values[index],
            label = "equalizer-curve-$index"
        ).value
    }
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("-15 dB", color = muted, fontSize = 10.sp)
            Text("0 dB", color = muted, fontSize = 10.sp)
            Text("+15 dB", color = muted, fontSize = 10.sp)
        }
        Canvas(Modifier.fillMaxWidth().height(112.dp)) {
            val left = 10.dp.toPx()
            val right = size.width - left
            val top = 5.dp.toPx()
            val bottom = size.height - 7.dp.toPx()
            val center = (top + bottom) / 2f
            val usableHeight = (bottom - top) * 0.43f
            val points = animated.mapIndexed { index, value ->
                Offset(
                    x = left + (right - left) * index / 4f,
                    y = center - (value / 1500f).coerceIn(-1f, 1f) * usableHeight
                )
            }

            for (line in 0..4) {
                val y = top + (bottom - top) * line / 4f
                drawLine(
                    color = muted.copy(alpha = if (line == 2) 0.34f else 0.13f),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = if (line == 2) 1.4.dp.toPx() else 1.dp.toPx()
                )
            }
            for (index in 0..4) {
                val x = left + (right - left) * index / 4f
                drawLine(
                    color = muted.copy(alpha = 0.12f),
                    start = Offset(x, top),
                    end = Offset(x, bottom),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val curve = androidx.compose.ui.graphics.Path().apply {
                moveTo(points.first().x, points.first().y)
                for (index in 0 until points.lastIndex) {
                    val current = points[index]
                    val next = points[index + 1]
                    val middleX = (current.x + next.x) / 2f
                    cubicTo(middleX, current.y, middleX, next.y, next.x, next.y)
                }
            }
            val fill = androidx.compose.ui.graphics.Path().apply {
                addPath(curve)
                lineTo(points.last().x, bottom)
                lineTo(points.first().x, bottom)
                close()
            }
            drawPath(
                fill,
                brush = Brush.verticalGradient(
                    colors = listOf(accent.copy(alpha = 0.27f), primary.copy(alpha = 0.015f)),
                    startY = top,
                    endY = bottom
                )
            )
            drawPath(
                curve,
                color = accent.copy(alpha = 0.22f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 10.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
            drawPath(
                curve,
                brush = Brush.horizontalGradient(listOf(primary, accent, primary)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 3.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
            )
            points.forEach { point ->
                drawCircle(accent.copy(alpha = 0.20f), 10.dp.toPx(), point)
                drawCircle(accent, 4.5.dp.toPx(), point)
                drawCircle(Color.White.copy(alpha = 0.95f), 1.8.dp.toPx(), point)
            }
        }
    }
}

@Composable
private fun LiveAudioSpectrum(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val playbackPrefs = remember {
        context.getSharedPreferences("night_melody_playback", android.content.Context.MODE_PRIVATE)
    }
    var audioSessionId by remember {
        mutableIntStateOf(playbackPrefs.getInt("audio_session_id", 0))
    }
    LaunchedEffect(Unit) {
        while (true) {
            val latestSessionId = playbackPrefs.getInt("audio_session_id", 0)
            if (latestSessionId != audioSessionId) audioSessionId = latestSessionId
            kotlinx.coroutines.delay(1_000L)
        }
    }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var levels by remember { mutableStateOf(List(32) { 0f }) }
    var peakLevels by remember { mutableStateOf(List(32) { 0f }) }
    var available by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        if (!granted) available = false
    }

    DisposableEffect(audioSessionId, hasPermission) {
        var visualizer: Visualizer? = null
        val mainHandler = Handler(Looper.getMainLooper())
        if (audioSessionId > 0 && hasPermission) {
            runCatching {
                Visualizer(audioSessionId).also { instance ->
                    val captureSize = visualizerCaptureSize(Visualizer.getCaptureSizeRange())
                        ?: error("No supported visualizer capture size")
                    instance.captureSize = captureSize
                    instance.setDataCaptureListener(
                        object : Visualizer.OnDataCaptureListener {
                            override fun onWaveFormDataCapture(
                                visualizer: Visualizer,
                                waveform: ByteArray,
                                samplingRate: Int
                            ) = Unit

                            override fun onFftDataCapture(
                                visualizer: Visualizer,
                                fft: ByteArray,
                                samplingRate: Int
                            ) {
                                val next = visualizerFftToBars(fft, samplingRateMilliHz = samplingRate)
                                mainHandler.post {
                                    levels = levels.indices.map { index ->
                                        (levels[index] * 0.68f + next[index] * 0.32f)
                                            .coerceIn(0f, 1f)
                                    }
                                    peakLevels = peakLevels.indices.map { index ->
                                        maxOf(next[index], (peakLevels[index] - 0.018f).coerceAtLeast(0f))
                                    }
                                }
                            }
                        },
                        10_000,
                        false,
                        true
                    )
                    instance.enabled = true
                    visualizer = instance
                    available = true
                }
            }.onFailure {
                available = false
            }
        } else {
            available = false
        }
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { visualizer?.enabled = false }
            runCatching { visualizer?.release() }
            visualizer = null
        }
    }

    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.17f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                    )
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.live_spectrum_title),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.titleSmall
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (available) stringResource(R.string.live_spectrum_active)
                else stringResource(R.string.live_spectrum_waiting),
                color = if (available) MaterialTheme.colorScheme.secondary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall
            )
        }
        val spectrumPrimary = MaterialTheme.colorScheme.primary
        val spectrumAccent = MaterialTheme.colorScheme.secondary
        Canvas(Modifier.fillMaxWidth().height(76.dp)) {
            val gap = 3.dp.toPx()
            val count = levels.size
            val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
            levels.forEachIndexed { index, level ->
                val height = (size.height * (0.08f + level * 0.88f)).coerceAtLeast(3.dp.toPx())
                val x = index * (barWidth + gap)
                val y = size.height - height
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            spectrumAccent,
                            spectrumPrimary,
                            spectrumPrimary.copy(alpha = 0.30f)
                        ),
                        startY = y,
                        endY = size.height
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, height),
                    cornerRadius = CornerRadius(barWidth / 2f)
                )
                if (level > 0.12f) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.68f),
                        topLeft = Offset(x, y),
                        size = Size(barWidth, 2.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
                val peakY = size.height - (size.height * (0.08f + peakLevels[index] * 0.88f))
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.82f),
                    topLeft = Offset(x, peakY.coerceIn(0f, size.height - 2.dp.toPx())),
                    size = Size(barWidth, 2.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }
        }
        // Match tick positions to the logarithmic 30 Hz–16 kHz spectrum scale.
        BoxWithConstraints(Modifier.fillMaxWidth().height(18.dp)) {
            val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
            val tickStyle = MaterialTheme.typography.labelSmall
            Text(
                "60 Hz",
                modifier = Modifier.align(Alignment.CenterStart)
                    .offset(x = maxWidth * 0.106f - 13.dp),
                color = tickColor,
                style = tickStyle
            )
            Text(
                "1 kHz",
                modifier = Modifier.align(Alignment.CenterStart)
                    .offset(x = maxWidth * 0.593f - 15.dp),
                color = tickColor,
                style = tickStyle
            )
            Text(
                "12 kHz",
                modifier = Modifier.align(Alignment.CenterStart)
                    .offset(x = maxWidth * 0.946f - 19.dp),
                color = tickColor,
                style = tickStyle
            )
        }
        if (!hasPermission) {
            TextButton(onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                Text(stringResource(R.string.live_spectrum_grant_permission))
            }
            Text(
                stringResource(R.string.live_spectrum_permission),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                stringResource(
                    if (audioSessionId <= 0) R.string.live_spectrum_start_playback
                    else R.string.live_spectrum_note
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun AudioControlSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val normalized = ((value.coerceIn(valueRange) - valueRange.start) /
        (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
    val animated = androidx.compose.animation.core.animateFloatAsState(
        targetValue = normalized,
        animationSpec = androidx.compose.animation.core.spring(
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium,
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy
        ),
        label = "audio-control-slider"
    ).value
    Canvas(
        modifier.fillMaxWidth().height(38.dp)
            .pointerInput(valueRange) {
                fun update(positionX: Float) {
                    val fraction = (positionX / size.width).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + fraction * (valueRange.endInclusive - valueRange.start))
                }
                detectTapGestures { update(it.x) }
            }
            .pointerInput(valueRange) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    onValueChange(valueRange.start + fraction * (valueRange.endInclusive - valueRange.start))
                }
            }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.coerceIn(valueRange),
                    valueRange
                )
                setProgress { target ->
                    onValueChange(target.coerceIn(valueRange))
                    true
                }
            }
    ) {
        val trackHeight = 7.dp.toPx()
        val centerY = size.height / 2f
        val left = 7.dp.toPx()
        val right = size.width - 7.dp.toPx()
        val trackWidth = right - left
        val thumbX = left + trackWidth * animated
        drawRoundRect(
            color = muted,
            topLeft = Offset(left, centerY - trackHeight / 2f),
            size = Size(trackWidth, trackHeight),
            cornerRadius = CornerRadius(trackHeight)
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(primary, accent)),
            topLeft = Offset(left, centerY - trackHeight / 2f),
            size = Size((thumbX - left).coerceAtLeast(0f), trackHeight),
            cornerRadius = CornerRadius(trackHeight)
        )
        drawCircle(accent.copy(alpha = 0.20f), 14.dp.toPx(), Offset(thumbX, centerY))
        drawRoundRect(
            color = accent,
            topLeft = Offset(thumbX - 10.dp.toPx(), centerY - 10.dp.toPx()),
            size = Size(20.dp.toPx(), 20.dp.toPx()),
            cornerRadius = CornerRadius(7.dp.toPx())
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.94f),
            topLeft = Offset(thumbX - 3.dp.toPx(), centerY - 3.dp.toPx()),
            size = Size(6.dp.toPx(), 6.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx())
        )
    }
}

@Composable
private fun AudioControlCard(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                    )
                )
            )
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            Surface(
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                shape = RoundedCornerShape(9.dp)
            ) {
                Text(
                    valueLabel,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        AudioControlSlider(
            label = title,
            value = value,
            valueRange = valueRange,
            onValueChange = onValueChange
        )
    }
}

@Composable
fun AudioTuningScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("night_melody_audio_effects", android.content.Context.MODE_PRIVATE)
    }
    var preset by remember { mutableStateOf(prefs.getString("preset", "Flat") ?: "Flat") }
    var bass by remember { mutableFloatStateOf(prefs.getInt("bass", 0).toFloat()) }
    var spatial by remember { mutableFloatStateOf(prefs.getInt("spatial", 0).toFloat()) }
    var loudness by remember { mutableFloatStateOf(prefs.getInt("loudness", 0).toFloat()) }
    var customBands by remember { mutableStateOf(prefs.getBoolean("custom_bands_enabled", false)) }
    val bands = remember {
        mutableStateListOf<Float>().apply {
            val saved = (0..4).map { prefs.getInt("band_$it", 0).toFloat() }
            val activePreset = equalizerPresetCurves[preset] ?: equalizerPresetCurves.getValue("Flat")
            addAll(if (customBands) saved else activePreset.map { (it * 100).toFloat() })
        }
    }
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 2.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(stringResource(R.string.audio_section), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleSmall)
        Column(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(Brush.linearGradient(listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                    MaterialTheme.colorScheme.surface,
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f)
                )))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f), shape)
                .padding(18.dp)
        ) {
            Text(stringResource(R.string.audio_processing), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(5.dp))
            Text(stringResource(R.string.audio_processing_note), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.equalizer_profile), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                    Text(
                        stringResource(presetNameRes(if (customBands) "Custom" else preset)),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Box {
                    FilledTonalButton(
                        onClick = { menu = true },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(stringResource(presetNameRes(preset)))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        listOf("Flat", "Bass", "Vocal", "Classical", "Jazz").forEach { option ->
                            DropdownMenuItem(text = { Text(stringResource(presetNameRes(option))) }, onClick = {
                                preset = option
                                customBands = false
                                val curve = equalizerPresetCurves.getValue(option)
                                curve.forEachIndexed { index, level -> bands[index] = (level * 100).toFloat() }
                                prefs.edit().putString("preset", option)
                                    .putBoolean("custom_bands_enabled", false)
                                    .apply {
                                        curve.forEachIndexed { index, level -> putInt("band_$index", level * 100) }
                                    }.apply()
                                menu = false
                            })
                        }
                    }
                }
            }
        }

        Column(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), shape)
                .padding(15.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.equalizer_bands), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.equalizer_bands_note), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
                Switch(
                    checked = customBands,
                    onCheckedChange = { enabled ->
                    if (enabled) {
                        // Snapshot the audible curve before custom mode; stale saved values
                        // must never replace the currently selected preset with zeros.
                        customBands = true
                        prefs.edit().putBoolean("custom_bands_enabled", true).apply {
                            bands.forEachIndexed { index, level -> putInt("band_$index", level.roundToInt()) }
                        }.apply()
                    } else {
                        val curve = equalizerPresetCurves[preset] ?: equalizerPresetCurves.getValue("Flat")
                        curve.forEachIndexed { index, level -> bands[index] = (level * 100).toFloat() }
                        customBands = false
                        prefs.edit().putBoolean("custom_bands_enabled", false).apply {
                            curve.forEachIndexed { index, level -> putInt("band_$index", level * 100) }
                        }.apply()
                    }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            }
            Spacer(Modifier.height(8.dp))
            LiveAudioSpectrum(Modifier.padding(bottom = 4.dp))
            EqualizerCurvePreview(bands.toList())
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                bandNameRes.forEachIndexed { index, nameRes ->
                    VerticalEqualizerBand(
                        label = stringResource(nameRes),
                        value = bands[index],
                        onValueChange = { value ->
                            bands[index] = value
                            customBands = true
                            prefs.edit().putBoolean("custom_bands_enabled", true).apply {
                                bands.forEachIndexed { bandIndex, level ->
                                    putInt("band_$bandIndex", level.roundToInt())
                                }
                            }.apply()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Text(stringResource(R.string.audio_processing), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleMedium)
        AudioControlCard(stringResource(R.string.bass_boost), "${bass.toInt()} / 1000", bass, 0f..1000f) {
            bass = it
            prefs.edit().putInt("bass", it.toInt()).apply()
        }
        AudioControlCard(stringResource(R.string.spatial_audio), "${spatial.toInt()} / 1000", spatial, 0f..1000f) {
            spatial = it
            prefs.edit().putInt("spatial", it.toInt()).apply()
        }
        AudioControlCard(stringResource(R.string.loudness_boost), "${loudness.toInt()} mB", loudness, 0f..1200f) {
            loudness = it
            prefs.edit().putInt("loudness", it.toInt()).apply()
        }

        OutlinedButton(
            onClick = {
                preset = "Flat"
                bass = 0f
                spatial = 0f
                loudness = 0f
                customBands = false
                for (index in bands.indices) bands[index] = 0f
                prefs.edit().putString("preset", "Flat")
                    .putBoolean("custom_bands_enabled", false)
                    .putInt("bass", 0).putInt("spatial", 0).putInt("loudness", 0)
                    .apply {
                        for (index in 0..4) putInt("band_$index", 0)
                    }.apply()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) { Text(stringResource(R.string.reset_audio)) }
    }
}
