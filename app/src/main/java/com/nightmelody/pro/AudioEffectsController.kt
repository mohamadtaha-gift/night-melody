package com.nightmelody.pro

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer

/**
 * Effects are attached to the active player audio session, never simulated in the UI.
 * Individual effects can be unsupported or restricted by the device/vendor.
 */
class AudioEffectsController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var sessionId: Int = 0
    private var userLoudnessGainMb: Int = 0
    private var replayGainBoostMb: Int = 0

    @Synchronized
    fun attach(audioSessionId: Int): Boolean {
        if (audioSessionId <= 0) return false
        if (sessionId == audioSessionId && listOfNotNull(equalizer, bassBoost, virtualizer, loudness).isNotEmpty()) return true
        release()
        sessionId = audioSessionId
        // Audio effects are vendor-dependent: one unsupported effect must not disable
        // the other effects that this device can provide.
        equalizer = runCatching { Equalizer(0, audioSessionId).apply { enabled = true } }.getOrNull()
        bassBoost = runCatching { BassBoost(0, audioSessionId).apply { enabled = true } }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, audioSessionId).apply { enabled = true } }.getOrNull()
        loudness = runCatching { LoudnessEnhancer(audioSessionId).apply { enabled = true } }.getOrNull()
        val attached = equalizer != null || bassBoost != null || virtualizer != null || loudness != null
        if (!attached) release()
        return attached
    }

    fun bandCount(): Int = runCatching { equalizer?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)

    fun bandRange(): Pair<Int, Int>? = runCatching {
        equalizer?.bandLevelRange?.let { it[0].toInt() to it[1].toInt() }
    }.getOrNull()

    fun bandCenterFrequenciesHz(): List<Int> = runCatching {
        val eq = equalizer ?: return emptyList()
        (0 until eq.numberOfBands.toInt()).map { eq.getCenterFreq(it.toShort()).toInt() / 1000 }
    }.getOrDefault(emptyList())

    fun applySavedSettings(context: android.content.Context) {
        val prefs = context.getSharedPreferences("night_melody_audio_effects", android.content.Context.MODE_PRIVATE)
        val curves = mapOf(
            "Flat" to listOf(0, 0, 0, 0, 0),
            "Bass" to listOf(6, 4, 1, -1, -2),
            "Vocal" to listOf(-2, 0, 4, 3, 0),
            "Classical" to listOf(4, 2, 0, 2, 4),
            "Jazz" to listOf(3, 1, -1, 2, 4)
        )
        val curve = curves[prefs.getString("preset", "Flat")] ?: curves.getValue("Flat")
        val custom = prefs.getBoolean("custom_bands_enabled", false)
        val customLevels = (0..4).map { prefs.getInt("band_$it", 0) }
        val count = bandCount()
        if (count > 0) {
            for (index in 0 until count) {
                val position = if (count == 1) 2f else index.toFloat() / (count - 1) * 4f
                val lower = position.toInt().coerceIn(0, 4)
                val upper = (lower + 1).coerceAtMost(4)
                val fraction = position - lower
                val source = if (custom) customLevels else curve.map { it * 100 }
                val level = (source[lower] * (1f - fraction) + source[upper] * fraction).toInt()
                setBandLevel(index, level)
            }
        }
        setBassStrength(prefs.getInt("bass", 0))
        setVirtualizerStrength(prefs.getInt("spatial", 0))
        userLoudnessGainMb = prefs.getInt("loudness", 0).coerceIn(0, 1800)
        applyCombinedLoudnessGain()
    }

    fun setBandLevel(index: Int, levelMb: Int) {
        runCatching {
            val eq = equalizer ?: return
            if (index in 0 until eq.numberOfBands.toInt()) {
                val range = eq.bandLevelRange
                eq.setBandLevel(index.toShort(), levelMb.coerceIn(range[0].toInt(), range[1].toInt()).toShort())
            }
        }
    }

    fun setBassStrength(value: Int) {
        runCatching { bassBoost?.setStrength(value.coerceIn(0, 1000).toShort()) }
    }

    fun setVirtualizerStrength(value: Int) {
        runCatching { virtualizer?.setStrength(value.coerceIn(0, 1000).toShort()) }
    }

    fun setLoudnessGain(millibels: Int) {
        userLoudnessGainMb = millibels.coerceIn(0, 1800)
        applyCombinedLoudnessGain()
    }

    fun setReplayGainGain(gainDb: Float) {
        replayGainBoostMb = (gainDb.coerceIn(0f, 18f) * 100f).toInt()
        applyCombinedLoudnessGain()
    }

    private fun applyCombinedLoudnessGain() {
        runCatching {
            loudness?.setTargetGain((userLoudnessGainMb + replayGainBoostMb).coerceIn(0, 1800))
        }
    }

    fun release() {
        runCatching { equalizer?.release() }; equalizer = null
        runCatching { bassBoost?.release() }; bassBoost = null
        runCatching { virtualizer?.release() }; virtualizer = null
        runCatching { loudness?.release() }; loudness = null
        sessionId = 0
        replayGainBoostMb = 0
    }
}