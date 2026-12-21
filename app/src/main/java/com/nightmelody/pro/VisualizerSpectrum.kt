package com.nightmelody.pro

import kotlin.math.hypot
import kotlin.math.pow

/** Converts Android Visualizer's signed interleaved FFT bytes into 32 normalized log bands. */
internal fun visualizerFftToBars(fft: ByteArray, barCount: Int = 32): List<Float> {
    if (barCount <= 0) return emptyList()
    if (fft.size < 4) return List(barCount) { 0f }
    val binCount = fft.size / 2
    return List(barCount) { bar ->
        val bin = (2.0.pow(bar / 5.0)).toInt().coerceIn(1, binCount - 1)
        val real = fft[bin * 2].toInt()
        val imaginary = fft[bin * 2 + 1].toInt()
        (hypot(real.toDouble(), imaginary.toDouble()) / 12.0).toFloat().coerceIn(0f, 1f)
    }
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
