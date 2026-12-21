package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSpeedFormatTest {
    @Test
    fun formatsWholeAndFractionalRatesWithoutTrailingZeroes() {
        assertEquals("1", formatPlaybackSpeed(1f))
        assertEquals("2", formatPlaybackSpeed(2f))
        assertEquals("0.5", formatPlaybackSpeed(0.5f))
        assertEquals("0.75", formatPlaybackSpeed(0.75f))
        assertEquals("1.25", formatPlaybackSpeed(1.25f))
        assertEquals("1.5", formatPlaybackSpeed(1.5f))
        assertEquals("1.75", formatPlaybackSpeed(1.75f))
    }

    @Test
    fun invalidRatesFallBackToNormalSpeed() {
        assertEquals("1", formatPlaybackSpeed(0f))
        assertEquals("1", formatPlaybackSpeed(-1f))
        assertEquals("1", formatPlaybackSpeed(Float.NaN))
        assertEquals("1", formatPlaybackSpeed(Float.POSITIVE_INFINITY))
    }
}
