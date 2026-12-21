package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class LrcLyricsTest {
    @Test
    fun parsesMultipleTimestampsAndSortsChronologically() {
        val lines = LrcLyrics.parse(
            "[00:02.50][00:01.2]Shared line\n[00:03:005]Third line"
        )

        assertEquals(
            listOf(
                LyricLine(1_200L, "Shared line"),
                LyricLine(2_500L, "Shared line"),
                LyricLine(3_005L, "Third line")
            ),
            lines
        )
    }

    @Test
    fun ignoresInvalidSecondsAndMalformedTimestamps() {
        val lines = LrcLyrics.parse(
            "[00:99.10]Invalid seconds\n[01:02.1234]Invalid fraction\n[01:02.34]Valid"
        )

        assertEquals(listOf(LyricLine(62_340L, "Valid")), lines)
    }

    @Test
    fun findsLatestActiveLineAndReturnsMinusOneBeforeFirstLine() {
        val lines = listOf(
            LyricLine(1_000L, "First"),
            LyricLine(2_000L, "Second"),
            LyricLine(4_000L, "Third")
        )

        assertEquals(-1, LrcLyrics.activeLineIndex(lines, 999L))
        assertEquals(1, LrcLyrics.activeLineIndex(lines, 3_000L))
        assertEquals(2, LrcLyrics.activeLineIndex(lines, 4_000L))
    }
}
