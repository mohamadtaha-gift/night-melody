package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import org.junit.Test
import java.util.Locale

@OptIn(UnstableApi::class)
class ReplayGainTest {
    @Test
    fun parsesGainAndPeakTagsSafely() {
        assertEquals(-7.03f, ReplayGain.parseGain("-7.03 dB")!!, 0.001f)
        assertEquals(-7.03f, ReplayGain.parseGain("  -7.03 DB  ")!!, 0.001f)
        assertEquals(1.5f, ReplayGain.parseGain("+1.5db")!!, 0.001f)
        assertEquals(0.988f, ReplayGain.parsePeak("0.988")!!, 0.0001f)
        assertEquals(null, ReplayGain.parseGain("NaN"))
        assertEquals(null, ReplayGain.parseGain("100 dB"))
        assertEquals(null, ReplayGain.parsePeak("-0.1"))
    }

    @Test
    fun readsReplayGainFromStaticVorbisAndId3FormatMetadata() {
        val vorbis = Metadata(
            VorbisComment("REPLAYGAIN_TRACK_GAIN", "-7.5 dB"),
            VorbisComment("REPLAYGAIN_TRACK_PEAK", "0.95")
        )
        val id3 = Metadata(TextInformationFrame("TXXX", "REPLAYGAIN_ALBUM_GAIN", "-4.25 dB"))
        val tags = ReplayGain.readTags(listOf(vorbis, id3))
        assertEquals(-7.5f, tags.trackGainDb!!, 0.001f)
        assertEquals(0.95f, tags.trackPeak!!, 0.001f)
        assertEquals(-4.25f, tags.albumGainDb!!, 0.001f)
    }

    @Test
    fun selectsTrackOrAlbumGainWithFallback() {
        val tags = ReplayGainTags(trackGainDb = -5f, albumGainDb = -8f)
        assertEquals(-5f, ReplayGain.gainDb(tags, ReplayGainMode.TRACK), 0.001f)
        assertEquals(-8f, ReplayGain.gainDb(tags, ReplayGainMode.ALBUM), 0.001f)
        assertEquals(0f, ReplayGain.gainDb(ReplayGainTags(), ReplayGainMode.TRACK), 0.001f)
        assertEquals(0f, ReplayGain.gainDb(tags, ReplayGainMode.OFF), 0.001f)
    }

    @Test
    fun clippingPreventionLimitsPositiveGainByPeak() {
        val tags = ReplayGainTags(trackGainDb = 6f, trackPeak = 2f)
        assertEquals(-6.0206f, ReplayGain.gainDb(tags, ReplayGainMode.TRACK), 0.01f)
        assertEquals(6f, ReplayGain.gainDb(tags, ReplayGainMode.TRACK, preventClipping = false), 0.001f)
    }

    @Test
    fun preampIsBoundedAndNegativeGainMapsToAttenuation() {
        val tags = ReplayGainTags(trackGainDb = -6f)
        assertEquals(-18f, ReplayGain.gainDb(tags, ReplayGainMode.TRACK, preampDb = -20f), 0.001f)
        assertEquals(1f, ReplayGain.attenuationVolume(3f), 0.001f)
        assertTrue(ReplayGain.attenuationVolume(-6f) in 0.49f..0.51f)
    }
    @Test
    fun readsTagsIndependentlyOfDeviceLocale() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val metadata = Metadata(
                VorbisComment("replaygain_track_gain", "-3.5 dB")
            )
            assertEquals(-3.5f, ReplayGain.readTags(metadata).trackGainDb!!, 0.001f)
        } finally {
            Locale.setDefault(originalLocale)
        }
    }

    @Test
    fun nonFinitePreampAndGainNeverProduceNonFiniteVolume() {
        val tags = ReplayGainTags(trackGainDb = 3f)
        assertEquals(3f, ReplayGain.gainDb(tags, ReplayGainMode.TRACK, Float.NaN), 0.001f)
        assertEquals(0f, ReplayGain.gainDb(tags, ReplayGainMode.TRACK, Float.POSITIVE_INFINITY), 0.001f)
        assertEquals(1f, ReplayGain.attenuationVolume(Float.NaN), 0.001f)
        assertTrue(ReplayGain.attenuationVolume(Float.POSITIVE_INFINITY).isFinite())
    }

}
