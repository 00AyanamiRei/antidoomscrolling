package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.WallMs

sealed interface RawSystemEvent {
    val timestamp: WallMs

    data class ActivityResumed(
        val packageName: String,
        val className: String?,
        override val timestamp: WallMs,
        val isInSplitScreen: Boolean = false,
        val isPictureInPicture: Boolean = false,
    ) : RawSystemEvent

    data class ActivityPaused(
        val packageName: String,
        val className: String?,
        override val timestamp: WallMs,
    ) : RawSystemEvent

    data class ScreenOn(
        override val timestamp: WallMs,
    ) : RawSystemEvent

    data class ScreenOff(
        override val timestamp: WallMs,
    ) : RawSystemEvent
}
