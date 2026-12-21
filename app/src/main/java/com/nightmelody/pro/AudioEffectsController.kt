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

    @Synchronized
    fun attach(audioSessionId: Int): Boolean {
        if (audioSessionId <= 0) return false
        if (sessionId == audioSessionId && equalizer != null) return true
        release()
        sessionId = audioSessionId
        return runCatching {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = true }
            bassBoost = runCatching { BassBoost(0, audioSessionId).apply { enabled = true } }.getOrNull()
            virtualizer = runCatching { Virtualizer(0, audioSessionId).apply { enabled = true } }.getOrNull()
            loudness = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
            true
        }.getOrElse {
            release()
            false
        }
    }

    fun bandCount(): Int = runCatching { equalizer?.numberOfBands?.toInt() ?: 0 }.getOrDefault(0)

    fun bandRange(): Pair<Int, Int>? = runCatching {
        equalizer?.bandLevelRange?.let { it[0].toInt() to it[1].toInt() }
    }.getOrNull()

    fun bandCenterFrequenciesHz(): List<Int> = runCatching {
        val eq = equalizer ?: return emptyList()
        (0 until eq.numberOfBands.toInt()).map { eq.getCenterFreq(it.toShort()).toInt() / 1000 }
    }.getOrDefault(emptyList())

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
        runCatching { loudness?.setTargetGain(millibels.coerceIn(0, 1800)) }
    }

    fun release() {
        runCatching { equalizer?.release() }; equalizer = null
        runCatching { bassBoost?.release() }; bassBoost = null
        runCatching { virtualizer?.release() }; virtualizer = null
        runCatching { loudness?.release() }; loudness = null
        sessionId = 0
    }
}