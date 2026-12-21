package com.nightmelody.pro

import kotlin.math.pow
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.mp3.Mp3InfoReplayGain
import androidx.media3.extractor.metadata.vorbis.VorbisComment

enum class ReplayGainMode { OFF, TRACK, ALBUM }

data class ReplayGainTags(
    val trackGainDb: Float? = null,
    val albumGainDb: Float? = null,
    val trackPeak: Float? = null,
    val albumPeak: Float? = null
)

object ReplayGain {
    @OptIn(UnstableApi::class)
    fun readTags(metadata: Metadata): ReplayGainTags {
        val values = mutableMapOf<String, String>()
        var lameTrackGain: Float? = null
        var lameAlbumGain: Float? = null
        var lamePeak: Float? = null
        for (index in 0 until metadata.length()) {
            when (val entry = metadata[index]) {
                is VorbisComment -> values[entry.key.uppercase()] = entry.value
                is TextInformationFrame -> {
                    if (entry.id == "TXXX" && !entry.description.isNullOrBlank()) {
                        values[entry.description.uppercase()] = entry.values.firstOrNull().orEmpty()
                    }
                }
                is Mp3InfoReplayGain -> {
                    lamePeak = entry.peak.takeIf { it > 0f && it.isFinite() }
                    listOfNotNull(entry.field1, entry.field2).forEach { field ->
                        when (field.name) {
                            Mp3InfoReplayGain.GainField.NAME_RADIO -> lameTrackGain = field.gain
                            Mp3InfoReplayGain.GainField.NAME_AUDIOPHILE -> lameAlbumGain = field.gain
                        }
                    }
                }
            }
        }
        return ReplayGainTags(
            trackGainDb = parseGain(values["REPLAYGAIN_TRACK_GAIN"]) ?: lameTrackGain,
            albumGainDb = parseGain(values["REPLAYGAIN_ALBUM_GAIN"]) ?: lameAlbumGain,
            trackPeak = parsePeak(values["REPLAYGAIN_TRACK_PEAK"]) ?: lamePeak,
            albumPeak = parsePeak(values["REPLAYGAIN_ALBUM_PEAK"])
        )
    }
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
