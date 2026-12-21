package com.nightmelody.pro

import kotlin.math.pow
import java.util.Locale
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment

enum class ReplayGainMode { OFF, TRACK, ALBUM }

data class ReplayGainTags(
    val trackGainDb: Float? = null,
    val albumGainDb: Float? = null,
    val trackPeak: Float? = null,
    val albumPeak: Float? = null
)

object ReplayGain {
    @androidx.annotation.OptIn(UnstableApi::class)
    fun readTags(metadata: Metadata): ReplayGainTags = readTags(listOf(metadata))

    @androidx.annotation.OptIn(UnstableApi::class)
    fun readTags(metadataSources: Iterable<Metadata>): ReplayGainTags {
        val values = mutableMapOf<String, String>()
        for (metadata in metadataSources) for (index in 0 until metadata.length()) {
            when (val entry = metadata[index]) {
                is VorbisComment -> values[entry.key.uppercase(Locale.ROOT)] = entry.value
                is TextInformationFrame -> {
                    val description = entry.description
                    if (entry.id == "TXXX" && !description.isNullOrBlank()) {
                        values[description.uppercase(Locale.ROOT)] = entry.values.firstOrNull().orEmpty()
                    }
                }

            }
        }
        return ReplayGainTags(
            trackGainDb = parseGain(values["REPLAYGAIN_TRACK_GAIN"]),
            albumGainDb = parseGain(values["REPLAYGAIN_ALBUM_GAIN"]),
            trackPeak = parsePeak(values["REPLAYGAIN_TRACK_PEAK"]),
            albumPeak = parsePeak(values["REPLAYGAIN_ALBUM_PEAK"])
        )
    }
    fun parseGain(value: String?): Float? {
        if (value.isNullOrBlank()) return null
        val normalized = value.trim().let { raw ->
            if (raw.endsWith("db", ignoreCase = true)) raw.dropLast(2).trim() else raw
        }
        val number = normalized.toFloatOrNull() ?: return null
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
        } + (preampDb.takeIf { it.isFinite() } ?: 0f).coerceIn(-12f, 12f)

        val peak = when (mode) {
            ReplayGainMode.OFF -> null
            ReplayGainMode.TRACK -> tags.trackPeak ?: tags.albumPeak
            ReplayGainMode.ALBUM -> tags.albumPeak ?: tags.trackPeak
        }
        val safeGain = if (preventClipping && peak != null && peak > 0f) {
            minOf(gain, -20f * kotlin.math.log10(peak))
        } else gain
        return (safeGain.takeIf { it.isFinite() } ?: 0f).coerceIn(-60f, 18f)
    }

    fun attenuationVolume(gainDb: Float): Float {
        val finiteGain = gainDb.takeIf { it.isFinite() } ?: 0f
        return if (finiteGain >= 0f) 1f
        else 10.0.pow(finiteGain.coerceAtLeast(-60f) / 20.0).toFloat()
    }
}
