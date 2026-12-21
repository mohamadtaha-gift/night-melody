package com.nightmelody.pro

internal enum class NavigationBackAction {
    DISMISS_NOW_PLAYING,
    POP_DETAIL,
    RETURN_TO_TRACKS,
    NONE
}

internal fun resolveNavigationBackAction(
    showNowPlaying: Boolean,
    isNestedDetail: Boolean,
    isLibraryTab: Boolean
): NavigationBackAction = when {
    showNowPlaying -> NavigationBackAction.DISMISS_NOW_PLAYING
    isNestedDetail -> NavigationBackAction.POP_DETAIL
    !isLibraryTab -> NavigationBackAction.RETURN_TO_TRACKS
    else -> NavigationBackAction.NONE
}
