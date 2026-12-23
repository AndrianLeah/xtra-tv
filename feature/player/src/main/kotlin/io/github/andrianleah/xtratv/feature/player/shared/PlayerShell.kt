package io.github.andrianleah.xtratv.feature.player.shared

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import kotlinx.coroutines.delay

// What the live, past-broadcast and clip screens share around their video: what shows over it and when to leave, the
// remote's keys and the focus, the video itself, and its time.

private val DPad = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)

/** The remote's OK: the D-pad's centre, or Enter on a keyboard; the shell and the seek bar both read it. */
internal val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/** The players' beat: the controls' timer ticks, and the time under the video is read again, this often. */
internal const val PLAYER_TICK_MS = 500L

/** What shows over the video ([ui]); [send] moves it on, and leaves the screen through [onLeave] when it says so. */
@Stable
internal class PlayerShell(private val onLeave: () -> Unit) {
    /** [ui] with the time gone by without a key, which nothing draws: kept apart, or each tick would draw the screen again. */
    private var now = PlayerUi()

    var ui by mutableStateOf(now)
        private set

    fun send(event: UiEvent) {
        val (next, leave) = now.on(event)
        now = next
        ui = next.copy(idleMs = 0)
        if (leave) onLeave()
    }
}

/** This screen's [PlayerShell]. While [awake] (a video plays or is about to) it also keeps the TV on, and the system's Back is [UiEvent.Back]. */
@Composable
internal fun rememberPlayerShell(onLeave: () -> Unit, awake: Boolean): PlayerShell {
    val leave by rememberUpdatedState(onLeave)
    val shell = remember { PlayerShell { leave() } }
    // The TV's screen-off timeout (5 min on the Shield) must not blank a video nobody touches. A paused picture, an end
    // screen or a question stands still: there the timeout is what saves an OLED from it.
    val view = LocalView.current
    DisposableEffect(view, awake) {
        view.keepScreenOn = awake
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { shell.send(UiEvent.Back) }
    return shell
}

/**
 * The player's black full-screen root, around the screen's [content].
 *
 * While the controls show, a tick every [PLAYER_TICK_MS] counts towards hiding them, unless [tickPaused] (read at each
 * tick: paused, or seeking). The remote's keys come here first: Back on its key up, before the focus system (left to it,
 * the first Back only clears focus from a panel row). Nothing else while [keysTaken]: an end screen, or the question
 * where to start, has its own buttons, keeps the focus and takes the keys itself. Otherwise OK or the D-pad shows hidden
 * controls, and while they show starts their 5 seconds again. For OK and the D-pad the root takes the focus on start,
 * whenever the controls hide, and when the keys come back to it, always unless [keysTaken]. [modifier] comes after the
 * keys and before the root's focus. While there is an [answer] (the raid card's Stay here), Back calls it instead, the
 * system's Back too, and so does OK with the controls hidden: no press leaves the player by mistake while a card asks.
 */
@Composable
internal fun PlayerRoot(
    shell: PlayerShell,
    keysTaken: Boolean,
    tickPaused: () -> Boolean,
    modifier: Modifier = Modifier,
    answer: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isTickPaused by rememberUpdatedState(tickPaused)
    LaunchedEffect(shell.ui.controlsVisible) {
        while (shell.ui.controlsVisible) {
            delay(PLAYER_TICK_MS)
            if (!isTickPaused()) shell.send(UiEvent.Tick(PLAYER_TICK_MS))
        }
    }
    // An end screen or a question takes the place of an open panel: it neither eats the first Back nor shows again on a replay.
    LaunchedEffect(keysTaken) { if (keysTaken && shell.ui.panel != Panel.None) shell.send(UiEvent.Back) }
    val root = remember { FocusRequester() }
    val answerOr = { event: UiEvent -> if (answer != null) answer() else shell.send(event) }
    // The system's Back, when no node has the focus to see the key first (one that had it went away): it answers too.
    // Registered after the shell's own, so it comes first.
    BackHandler(enabled = answer != null) { answer?.invoke() }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Back) {
                    if (event.type == KeyEventType.KeyUp) answerOr(UiEvent.Back)
                    return@onPreviewKeyEvent true
                }
                if (keysTaken || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val hidden = !shell.ui.controlsVisible
                when {
                    hidden && event.key in OkKeys -> true.also { answerOr(UiEvent.Ok) }
                    hidden && event.key in DPad -> true.also { shell.send(UiEvent.Key) }
                    else -> false.also { if (event.key in DPad || event.key in OkKeys) shell.send(UiEvent.Key) }
                }
            }
            .then(modifier)
            .focusRequester(root)
            .focusable(),
        content = content,
    )
    LaunchedEffect(shell.ui.controlsVisible, shell.ui.panel, keysTaken) { if (!shell.ui.controlsVisible && !keysTaken) root.requestFocus() }
}

/**
 * The video: the app's one player in a `PlayerView` without its own controls, filling its box. The player outlives every
 * screen, so a view that goes lets go of it, or the player would keep each one, and its activity, for ever.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun PlayerSurface(player: Player?, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { context -> PlayerView(context).apply { useController = false; this.player = player } },
        modifier = modifier.fillMaxSize(),
        onRelease = { it.player = null },
    )
}

/**
 * Where the video is, how long it is and, for a live stream's recording, how far behind live; a seek sets [positionMs] at
 * once. It changes at every tick: the screens hand it down whole, and only the bar that draws it reads it.
 */
@Stable
internal class PlaybackTime(positionMs: Long = 0, durationMs: Long = 0, behindMs: Long = 0) {
    var positionMs by mutableLongStateOf(positionMs)
    var durationMs by mutableLongStateOf(durationMs)
    var behindMs by mutableLongStateOf(behindMs)
}

/**
 * The video's [PlaybackTime], read from [position], [duration] and [behind] at once and then every [PLAYER_TICK_MS] while
 * [active]; when [active] or the [source] (live, or a recording) changes, the reading stops or starts again.
 */
@Composable
internal fun rememberPlaybackTime(
    active: Boolean,
    position: () -> Long,
    duration: () -> Long,
    behind: () -> Long = { 0L },
    source: Any? = null,
): PlaybackTime {
    val time = remember { PlaybackTime() }
    val readPosition by rememberUpdatedState(position)
    val readDuration by rememberUpdatedState(duration)
    val readBehind by rememberUpdatedState(behind)
    LaunchedEffect(active, source) {
        if (!active) return@LaunchedEffect
        while (true) {
            time.positionMs = readPosition()
            time.durationMs = readDuration()
            time.behindMs = readBehind()
            delay(PLAYER_TICK_MS)
        }
    }
    return time
}

@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Opening() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        LoadingIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(XtraTheme.size.loadingSmall))
    }
}
