package com.nightmelody.pro

data class LyricLine(val timeMs: Long, val text: String)

object LrcLyrics {
    private val timestamp = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")

    /** Parses valid LRC timestamps, including multiple timestamps on one line. */
    fun parse(source: String): List<LyricLine> {
        val output = mutableListOf<LyricLine>()
        source.lineSequence().forEach { raw ->
            val matches = timestamp.findAll(raw).toList()
            if (matches.isEmpty()) return@forEach
            val text = timestamp.replace(raw, "").trim()
            matches.forEach matchLoop@{ match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: return@matchLoop
                val seconds = match.groupValues[2].toLongOrNull() ?: return@matchLoop
                if (seconds !in 0L..59L) return@matchLoop

                val fractionRaw = match.groupValues[3]
                val millis = when (fractionRaw.length) {
                    1 -> fractionRaw.toLongOrNull()?.times(100L)
                    2 -> fractionRaw.toLongOrNull()?.times(10L)
                    3 -> fractionRaw.toLongOrNull()
                    else -> 0L
                } ?: return@matchLoop

                val timeMs = runCatching {
                    Math.addExact(
                        Math.multiplyExact(Math.addExact(Math.multiplyExact(minutes, 60L), seconds), 1000L),
                        millis
                    )
                }.getOrNull() ?: return@matchLoop
                output += LyricLine(timeMs, text)
            }
        }
        return output.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var low = 0
        var high = lines.lastIndex
        var answer = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                answer = mid
                low = mid + 1
            } else high = mid - 1
        }
        return answer
    }
}
