package com.nightmelody.pro

/** Pure queue-resume selection logic, indexed against the original persisted queue. */
internal data class QueueRestoreSelection(
    val restoredIndex: Int,
    val positionMs: Long
)

internal data class QueueWindow(
    val startIndex: Int,
    val endExclusive: Int,
    val currentIndexInWindow: Int
)

internal object QueueRestorePolicy {
    /**
     * Keeps a bounded window around the current track for unusually large queues.
     * The selected track remains inside the persisted window.
     */
    fun window(itemCount: Int, currentIndex: Int, maxItems: Int): QueueWindow? {
        if (itemCount <= 0 || maxItems <= 0) return null
        val safeCurrent = currentIndex.coerceIn(0, itemCount - 1)
        val size = minOf(itemCount, maxItems)
        val start = (safeCurrent - size / 2).coerceIn(0, itemCount - size)
        return QueueWindow(start, start + size, safeCurrent - start)
    }

    /**
     * Keeps the saved track when available; otherwise resumes at the next surviving
     * original entry, or the final surviving entry if none follow it.
     * A position is retained only when the exact saved entry survives.
     */
    fun select(
        savedIndex: Int,
        savedPositionMs: Long,
        survivingOriginalIndices: List<Int>
    ): QueueRestoreSelection? {
        val survivors = survivingOriginalIndices.asSequence()
            .filter { it >= 0 }
            .distinct()
            .sorted()
            .toList()
        if (survivors.isEmpty()) return null
        val target = savedIndex.coerceAtLeast(0)
        val originalIndex = survivors.firstOrNull { it >= target }
            ?: survivors.last()
        val restoredIndex = survivors.indexOf(originalIndex)
        return QueueRestoreSelection(
            restoredIndex = restoredIndex,
            positionMs = if (originalIndex == target) savedPositionMs.coerceAtLeast(0L) else 0L
        )
    }
}
