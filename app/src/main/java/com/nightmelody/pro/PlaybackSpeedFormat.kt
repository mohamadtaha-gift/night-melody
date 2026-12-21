package com.nightmelody.pro

import java.util.Locale

/**
 * Formats supported playback rates without noisy trailing zeroes and independently of device locale.
 */
internal fun formatPlaybackSpeed(speed: Float): String {
    if (!speed.isFinite() || speed <= 0f) return "1"
    return String.format(Locale.ROOT, "%.2f", speed)
        .trimEnd('0')
        .trimEnd('.')
}
