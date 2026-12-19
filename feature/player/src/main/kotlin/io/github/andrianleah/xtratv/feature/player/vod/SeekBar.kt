package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.designsystem.WavyBar
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.feature.player.OkKeys

/** 10 seconds a press; 30 once a key has been held for a second. */
fun seekStep(heldMs: Long): Long = if (heldMs >= HOLD_MS) 30_000 else 10_000

private const val HOLD_MS = 1_000L

/** A seek asked this recently still counts as the position: the player has not caught up with it yet. */
private const val SEEK_SETTLE_MS = 2_000L

/**
 * The design's "Wavy bar", [width] wide and a bar row high: the played part up to the thumb, a wave while it is [moving] (it plays, and
 * nobody is seeking). With focus, Left and Right move
 * a target (shown through [onTarget], for the time bubble and the preview) and the video seeks to it, through
 * [onSeek], when the key is let go, or when another key comes first; OK plays or pauses.
 */
@Composable
internal fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    target: Long?,
    width: Dp,
    onTarget: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    moving: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Kept here, not read back from the parameters: a quick press and release must not see stale values.
    var pending by remember { mutableStateOf<Long?>(null) }
    var pressedAt by remember { mutableLongStateOf(-1L) }
    var lastSeek by remember { mutableStateOf<Long?>(null) }
    var lastSeekAt by remember { mutableLongStateOf(0L) }
    val shown = target ?: positionMs
    val fraction = if (durationMs > 0) (shown.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    // The seek ends: the video goes to the target, and the target goes.
    fun letGo(time: Long) {
        pending?.let {
            onSeek(it)
            lastSeek = it
            lastSeekAt = time
        }
        pending = null
        pressedAt = -1
        onTarget(null)
    }
    // Gone in the middle of a seek (the video ended, say): its target goes too, or the screen would keep showing it.
    val currentOnTarget by rememberUpdatedState(onTarget)
    DisposableEffect(Unit) { onDispose { if (pending != null) currentOnTarget(null) } }
    Box(
        modifier
            .size(width, XtraTheme.size.barHeight)
            .testTag("seek-bar")
            .onKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionRight -> 1
                    Key.DirectionLeft -> -1
                    else -> 0
                }
                val time = event.nativeKeyEvent.eventTime
                // Another key while a seek is under way: its letting go never came here. The seek ends as if it had, so
                // the target never stays up, and this key does what it does.
                if (direction == 0 && event.type == KeyEventType.KeyDown && pending != null) letGo(time)
                when {
                    direction != 0 && event.type == KeyEventType.KeyDown -> {
                        if (pressedAt < 0 || event.nativeKeyEvent.repeatCount == 0) pressedAt = time
                        val base = pending ?: lastSeek?.takeIf { time - lastSeekAt < SEEK_SETTLE_MS } ?: positionMs
                        val next = (base + direction * seekStep(time - pressedAt)).coerceAtLeast(0).let { if (durationMs > 0) it.coerceAtMost(durationMs) else it }
                        pending = next
                        onTarget(next)
                        true
                    }
                    direction != 0 && event.type == KeyEventType.KeyUp -> {
                        letGo(time)
                        true
                    }
                    event.key in OkKeys -> {
                        if (event.type == KeyEventType.KeyUp) onPlayPause()
                        true
                    }
                    else -> false
                }
            }
            .focusable(interactionSource = interaction),
        contentAlignment = Alignment.Center,
    ) {
        WavyBar({ fraction }, moving = moving && target == null, Modifier.fillMaxSize(), thumb = true, focused = focused)
    }
}
