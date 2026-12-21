package com.nightmelody.pro

/** Pure queue-resume selection logic, indexed against the original persisted queue. */
internal data class QueueRestoreSelection(
    val restoredIndex: Int,
    val positionMs: Long
)

internal object QueueRestorePolicy {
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
