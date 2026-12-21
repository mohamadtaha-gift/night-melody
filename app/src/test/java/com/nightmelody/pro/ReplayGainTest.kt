package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
