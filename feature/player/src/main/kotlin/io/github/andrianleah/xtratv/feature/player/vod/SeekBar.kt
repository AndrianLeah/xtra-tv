package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.px

/** 10 seconds a press; 30 once a key has been held for a second. */
fun seekStep(heldMs: Long): Long = if (heldMs >= HOLD_MS) 30_000 else 10_000

private const val HOLD_MS = 1_000L

/** A seek asked this recently still counts as the position: the player has not caught up with it yet. */
private const val SEEK_SETTLE_MS = 2_000L

private val OkKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Mockup component "Seek bar", [width] px: the played part in purple up to the thumb. With focus, Left and Right move
 * a target (shown through [onTarget], for the time bubble and the preview) and the video seeks to it, through
 * [onSeek], when the key is let go; OK plays or pauses.
 */
@Composable
internal fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    target: Long?,
    width: Int,
    onTarget: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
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
    Canvas(
        modifier
            .size(width.px, 32.px)
            .testTag("seek-bar")
            .onKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionRight -> 1
                    Key.DirectionLeft -> -1
                    else -> 0
                }
                val time = event.nativeKeyEvent.eventTime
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
                        pending?.let {
                            onSeek(it)
                            lastSeek = it
                            lastSeekAt = time
                        }
                        pending = null
                        pressedAt = -1
                        onTarget(null)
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
    ) {
        val bar = (if (focused) 10.px else 6.px).toPx()
        val top = (size.height - bar) / 2
        val radius = CornerRadius(bar / 2)
        drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(0f, top), Size(size.width, bar), radius)
        val x = size.width * fraction
        drawRoundRect(AccentTones.shape, Offset(0f, top), Size(x, bar), radius)
        if (focused) drawCircle(AccentTones.text, radius = 16.px.toPx(), center = Offset(x, size.height / 2))
    }
}
