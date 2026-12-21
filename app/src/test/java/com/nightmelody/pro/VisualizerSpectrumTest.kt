package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualizerSpectrumTest {
    @Test
    fun emptyAndShortFftProduceSilence() {
        assertEquals(List(32) { 0f }, visualizerFftToBars(byteArrayOf()))
        assertEquals(List(4) { 0f }, visualizerFftToBars(byteArrayOf(1, 2, 3), 4))
    }

    @Test
    fun fftMagnitudesAreNormalizedAndClamped() {
        val fft = ByteArray(512)
        fft[4] = 120 // real component of bin 2
        fft[5] = 0
        val bars = visualizerFftToBars(fft)
        assertTrue(bars[5] > 0.8f)
        assertTrue(bars.all { it in 0f..1f })
    }

    @Test
    fun requestedBandCountIsRespected() {
        assertEquals(8, visualizerFftToBars(ByteArray(64), 8).size)
        assertEquals(emptyList<Float>(), visualizerFftToBars(ByteArray(64), 0))
    }
}
