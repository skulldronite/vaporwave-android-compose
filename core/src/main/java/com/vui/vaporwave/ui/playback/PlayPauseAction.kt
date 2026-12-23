package com.vui.vaporwave.ui.playback

/** What the play / pause button should do for the player's current state. */
internal enum class PlayPauseAction {
    /** Playing, or about to be (buffering): pause. */
    Pause,

    /** Paused and ready: carry on. */
    Resume,

    /** Nothing prepared (never started, or stopped by an error): prepare, then play. */
    PrepareAndResume,

    /** The queue ran out: start again from the default position, then play. */
    RestartAndResume,
}
