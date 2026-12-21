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
        assertTrue(bars[8] > 0.8f)
        assertTrue(bars.all { it in 0f..1f })
    }

    @Test
    fun logarithmicBandsCoverLowAndHighFrequencies() {
        val fft = ByteArray(512)
        fft[2 * 2] = 100 // bin 2, about 172 Hz at 44.1 kHz
        fft[100 * 2] = 110 // bin 100, about 8.6 kHz at 44.1 kHz
        val bars = visualizerFftToBars(fft)
        assertTrue(bars[8] > 0.8f)
        assertTrue(bars[28] > 0.8f)
        assertTrue(bars.take(5).all { it == 0f })
    }

    @Test
    fun sampleRateChangesFrequencyPositionAndInvalidRateIsSilent() {
        val fft = ByteArray(512).also { it[200] = 110 }
        val fullRate = visualizerFftToBars(fft, samplingRateMilliHz = 44_100_000)
        val halfRate = visualizerFftToBars(fft, samplingRateMilliHz = 22_050_000)
        assertTrue(fullRate.indices.maxBy { fullRate[it] } > halfRate.indices.maxBy { halfRate[it] })
        assertEquals(List(32) { 0f }, visualizerFftToBars(fft, samplingRateMilliHz = 0))
    }

    @Test
    fun magnitudeUsesPerceptualDbScaleAndHandlesSilence() {
        assertEquals(0f, visualizerMagnitudeToLevel(0, 0), 0.0001f)
        assertEquals(1f, visualizerMagnitudeToLevel(128, 0), 0.0001f)
        val quiet = visualizerMagnitudeToLevel(2, 0)
        val medium = visualizerMagnitudeToLevel(32, 0)
        assertTrue(quiet > 0f)
        assertTrue(medium > quiet)
        assertTrue(medium < 1f)
    }

    @Test
    fun requestedBandCountIsRespected() {
        assertEquals(8, visualizerFftToBars(ByteArray(64), 8).size)
        assertEquals(emptyList<Float>(), visualizerFftToBars(ByteArray(64), 0))
    }
    @Test
    fun captureSizeIsPowerOfTwoAndWithinReportedRange() {
        assertEquals(512, visualizerCaptureSize(intArrayOf(128, 1024)))
        assertEquals(512, visualizerCaptureSize(intArrayOf(200, 700)))
        assertEquals(null, visualizerCaptureSize(intArrayOf(300, 500)))
        assertEquals(null, visualizerCaptureSize(intArrayOf(0, 1024)))
        assertEquals(1, visualizerCaptureSize(intArrayOf(1, 1024), 1))
    }

}
