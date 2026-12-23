package io.github.andrianleah.xtratv.feature.player.shared

enum class Panel { None, Quality, Speed, Chapters, Info, Chat, /** The question before an unfollow, over the player. */ Unfollow }

sealed interface UiEvent {
    /** OK on the remote. */
    data object Ok : UiEvent

    /** Any other D-pad key. */
    data object Key : UiEvent

    data object Back : UiEvent

    data class Open(val panel: Panel) : UiEvent

    data class Tick(val ms: Long) : UiEvent
}

/**
 * What is on screen over the video. OK or a D-pad key shows the controls, which hide after 5 seconds without input
 * unless a panel is open; Back closes the open panel, then leaves the player.
 */
data class PlayerUi(val controlsVisible: Boolean = false, val panel: Panel = Panel.None, val idleMs: Long = 0) {
    /** The next state, and whether to leave the screen. */
    fun on(event: UiEvent): Pair<PlayerUi, Boolean> = when (event) {
        UiEvent.Ok, UiEvent.Key -> copy(controlsVisible = true, idleMs = 0) to false
        is UiEvent.Open -> copy(controlsVisible = true, panel = event.panel, idleMs = 0) to false
        UiEvent.Back -> if (panel != Panel.None) copy(panel = Panel.None, idleMs = 0) to false else this to true
        is UiEvent.Tick -> {
            val idle = idleMs + event.ms
            (if (panel == Panel.None && idle >= HIDE_AFTER_MS) copy(controlsVisible = false, idleMs = idle) else copy(idleMs = idle)) to false
        }
    }

    private companion object {
        const val HIDE_AFTER_MS = 5_000L
    }
}
