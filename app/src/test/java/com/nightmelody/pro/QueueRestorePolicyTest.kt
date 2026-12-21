package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueRestorePolicyTest {
    @Test
    fun emptySurvivingQueueCannotBeRestored() {
        assertNull(QueueRestorePolicy.select(2, 12_000L, emptyList()))
    }

    @Test
    fun preservesExactTrackAndNonNegativePosition() {
        assertEquals(
            QueueRestoreSelection(restoredIndex = 1, positionMs = 12_000L),
            QueueRestorePolicy.select(4, 12_000L, listOf(1, 4, 7))
        )
        assertEquals(
            QueueRestoreSelection(restoredIndex = 1, positionMs = 0L),
            QueueRestorePolicy.select(4, -50L, listOf(1, 4, 7))
        )
    }

    @Test
    fun skipsRemovedCurrentTrackAndResetsPosition() {
        assertEquals(
            QueueRestoreSelection(restoredIndex = 1, positionMs = 0L),
            QueueRestorePolicy.select(3, 45_000L, listOf(0, 5, 8))
        )
    }

    @Test
    fun fallsBackToLastSurvivingTrackWhenNoLaterTrackExists() {
        assertEquals(
            QueueRestoreSelection(restoredIndex = 1, positionMs = 0L),
            QueueRestorePolicy.select(99, 45_000L, listOf(2, 6))
        )
    }

    @Test
    fun normalizesSurvivingIndicesBeforeSelectingRestoreTarget() {
        assertEquals(
            QueueRestoreSelection(restoredIndex = 1, positionMs = 0L),
            QueueRestorePolicy.select(4, 20_000L, listOf(8, 5, 5, -1, 2))
        )
        assertNull(QueueRestorePolicy.select(0, 20_000L, listOf(-1, -2)))
    }

    @Test
    fun negativeSavedIndexSelectsFirstSurvivingEntry() {
        assertEquals(
            QueueRestoreSelection(restoredIndex = 0, positionMs = 0L),
            QueueRestorePolicy.select(-1, 45_000L, listOf(2, 6))
        )
    }
}
