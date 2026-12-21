package com.nightmelody.pro

import kotlin.math.pow

enum class ReplayGainMode { OFF, TRACK, ALBUM }

data class ReplayGainTags(
    val trackGainDb: Float? = null,
    val albumGainDb: Float? = null,
    val trackPeak: Float? = null,
    val albumPeak: Float? = null
)

object ReplayGain {
    fun parseGain(value: String?): Float? {
        if (value.isNullOrBlank()) return null
        val number = value.trim().removeSuffix("dB").trim().toFloatOrNull() ?: return null
        return number.takeIf { it.isFinite() && it in -60f..24f }
    }

    fun parsePeak(value: String?): Float? {
        if (value.isNullOrBlank()) return null
        val peak = value.trim().toFloatOrNull() ?: return null
        return peak.takeIf { it.isFinite() && it > 0f && it <= 16f }
    }

    fun gainDb(
        tags: ReplayGainTags,
        mode: ReplayGainMode,
        preampDb: Float = 0f,
        preventClipping: Boolean = true
    ): Float {
        if (mode == ReplayGainMode.OFF) return 0f
        val gain = when (mode) {
            ReplayGainMode.OFF -> 0f
            ReplayGainMode.TRACK -> tags.trackGainDb ?: tags.albumGainDb ?: 0f
            ReplayGainMode.ALBUM -> tags.albumGainDb ?: tags.trackGainDb ?: 0f
        } + preampDb.coerceIn(-12f, 12f)

        val peak = when (mode) {
            ReplayGainMode.OFF -> null
            ReplayGainMode.TRACK -> tags.trackPeak ?: tags.albumPeak
            ReplayGainMode.ALBUM -> tags.albumPeak ?: tags.trackPeak
        }
        val safeGain = if (preventClipping && peak != null && peak > 0f) {
            minOf(gain, -20f * kotlin.math.log10(peak))
        } else gain
        return safeGain.coerceIn(-60f, 18f)
    }

    fun attenuationVolume(gainDb: Float): Float =
        if (gainDb >= 0f) 1f else 10.0.pow(gainDb.coerceAtLeast(-60f) / 20.0).toFloat()
}
