package com.nightmelody.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationBackPolicyTest {
    @Test
    fun nowPlayingIsDismissedBeforeOtherDestinations() {
        assertEquals(
            NavigationBackAction.DISMISS_NOW_PLAYING,
            resolveNavigationBackAction(true, true, false)
        )
    }

    @Test
    fun nestedDetailIsPoppedBeforeReturningToLibraryRoot() {
        assertEquals(
            NavigationBackAction.POP_DETAIL,
            resolveNavigationBackAction(false, true, false)
        )
    }

    @Test
    fun nonLibraryDestinationReturnsToTracks() {
        assertEquals(
            NavigationBackAction.RETURN_TO_TRACKS,
            resolveNavigationBackAction(false, false, false)
        )
    }

    @Test
    fun libraryRootLeavesSystemBackUnconsumed() {
        assertEquals(
            NavigationBackAction.NONE,
            resolveNavigationBackAction(false, false, true)
        )
    }
}
