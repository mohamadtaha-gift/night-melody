package com.nightmelody.pro

import kotlin.math.hypot
import kotlin.math.log10

/** Converts Android Visualizer's signed interleaved FFT bytes into 32 normalized log bands. */
internal fun visualizerFftToBars(
    fft: ByteArray,
    barCount: Int = 32,
    samplingRateMilliHz: Int = 44_100_000
): List<Float> {
    if (barCount <= 0) return emptyList()
    if (fft.size < 4 || samplingRateMilliHz <= 0) return List(barCount) { 0f }
    val binCount = fft.size / 2
    val sampleRateHz = samplingRateMilliHz / 1_000f
    val binWidthHz = sampleRateHz / fft.size
    val minFrequency = 30f
    val maxFrequency = minOf(16_000f, sampleRateHz / 2f).coerceAtLeast(minFrequency + 1f)
    val logRange = kotlin.math.ln(maxFrequency / minFrequency)
    return List(barCount) { bar ->
        val lowerHz = minFrequency * kotlin.math.exp(logRange * bar / barCount)
        val upperHz = minFrequency * kotlin.math.exp(logRange * (bar + 1) / barCount)
        val firstBin = (lowerHz / binWidthHz).toInt().coerceIn(1, binCount - 1)
        val lastBin = (upperHz / binWidthHz).toInt().coerceIn(firstBin, binCount - 1)
        var peak = 0f
        for (bin in firstBin..lastBin) {
            val real = fft[bin * 2].toInt()
            val imaginary = fft[bin * 2 + 1].toInt()
            val magnitude = visualizerMagnitudeToLevel(real, imaginary)
            peak = maxOf(peak, magnitude)
        }
        peak
    }
}

/** Maps raw FFT magnitude to a perceptual dBFS-style 0..1 meter with a -72 dB floor. */
internal fun visualizerMagnitudeToLevel(real: Int, imaginary: Int): Float {
    val magnitude = hypot(real.toDouble(), imaginary.toDouble())
    if (!magnitude.isFinite() || magnitude <= 0.0) return 0f
    val decibels = (20.0 * log10(magnitude / 128.0)).coerceIn(-72.0, 0.0)
    return ((decibels + 72.0) / 72.0).toFloat().coerceIn(0f, 1f)
}

/** Selects a legal power-of-two capture size within Android Visualizer's reported range. */
internal fun visualizerCaptureSize(range: IntArray, preferred: Int = 512): Int? {
    if (range.size < 2 || range[0] <= 0 || range[1] < range[0]) return null
    val minPower = if (Integer.bitCount(range[0]) == 1) range[0] else Integer.highestOneBit(range[0]) shl 1
    val maxPower = Integer.highestOneBit(range[1])
    if (minPower <= 0 || maxPower < minPower) return null
    val target = preferred.coerceIn(minPower, maxPower)
    return Integer.highestOneBit(target).coerceAtLeast(minPower)
}
