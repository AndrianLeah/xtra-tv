package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.feature.player.vod.SeekBar
import kotlin.math.roundToInt

/** How far behind live, as on the bar: "−0:18", "−1:05:30" (U+2212 minus). */
fun behindLabel(ms: Long): String = "−" + formatDuration(ms.coerceAtLeast(0) / 1_000)

/** The live span the bar stands for while live: a rewind is how far Left moved back from its end. */
private const val LIVE_SPAN_MS = 24 * 3_600_000L

/** At the recording's end, Right has nothing left to seek and moves to Back to live. */
private const val END_SLACK_MS = 1_000L

/**
 * The live controls' bar (mockups "Player — live bar: …"), [modifier] giving its width. [LivePosition.Live]: the time
 * since the broadcast started, a full bar and the LIVE mark; with [canRewind], Left on the bar rewinds into the
 * recording ([onRewind] with how far, 10 s a press and 30 s held, as on past broadcasts). [LivePosition.Behind]: the
 * recording's own [SeekBar] ([onSeek] with the new position), how far behind, and Back to live. The bar is a wave while [playing].
 */
@Composable
internal fun LiveBar(
    position: LivePosition,
    behindMs: Long,
    positionMs: Long,
    durationMs: Long,
    uptimeMs: Long?,
    canRewind: Boolean,
    onRewind: (Long) -> Unit,
    onSeek: (Long) -> Unit,
    onBackToLive: () -> Unit,
    barFocus: FocusRequester,
    modifier: Modifier = Modifier,
    beside: Boolean = true,
    playing: Boolean = true,
) {
    // Mockups: the time slot, the gap after the bar and the end slot, in the black bars beside the chat or over the video.
    val timeSlot = if (beside) 94 else 120
    val behind = position is LivePosition.Behind
    // Behind, the focused thumb at the bar's end needs room before "−0:18" (mockup 2: 20 px).
    val gap = if (beside && !behind) 10 else 20
    val endSlot = if (beside) 94 else 100
    val timeSize = if (beside) 22 else 24
    val backFocus = remember { FocusRequester() }
    var target by remember { mutableStateOf<Long?>(null) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val time = if (behind) (target ?: positionMs) else uptimeMs
        Box(Modifier.width(timeSlot.px)) {
            if (time != null) Text(formatDuration(time / 1_000), style = XtraType.body(timeSize), color = XtraColors.Text, maxLines = 1)
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            // The seek bar is sized in mockup pixels; one is half a dp (see px).
            val width = (maxWidth.value * 2f).roundToInt()
            if (behind) {
                SeekBar(
                    positionMs = positionMs, durationMs = durationMs, target = target, width = width,
                    onTarget = { target = it }, onSeek = onSeek, onPlayPause = {}, moving = playing,
                    modifier = Modifier
                        .onPreviewKeyEvent { event ->
                            val atEnd = durationMs > 0 && (target ?: positionMs) >= durationMs - END_SLACK_MS
                            if (event.key == Key.DirectionRight && event.type == KeyEventType.KeyDown && atEnd) {
                                runCatching { backFocus.requestFocus() }
                                true
                            } else {
                                false
                            }
                        }
                        .focusRequester(barFocus),
                )
            } else {
                // Full while live; Left on it moves a target back from the end, and letting go rewinds that far.
                SeekBar(
                    positionMs = LIVE_SPAN_MS, durationMs = LIVE_SPAN_MS, target = target, width = width,
                    onTarget = { target = it }, onSeek = { to -> (LIVE_SPAN_MS - to).takeIf { it > 0 }?.let(onRewind) }, onPlayPause = {}, moving = playing,
                    modifier = Modifier.focusProperties { canFocus = canRewind }.focusRequester(barFocus),
                )
            }
        }
        Spacer(Modifier.width(gap.px))
        if (behind) {
            Text(behindLabel(behindMs), style = XtraType.body(timeSize), color = XtraColors.Meta, maxLines = 1)
            Spacer(Modifier.width(20.px))
            PillButton(
                stringResource(R.string.live_back_to_live), onBackToLive, Modifier.focusRequester(backFocus),
                unfocusedColor = XtraColors.ButtonOnSurface, size = PillButtonSize.Compact,
            )
        } else {
            // At least the mockup's slot; wider for a longer mark ("IN DIRETTA"), the bar giving way.
            Box(Modifier.widthIn(min = endSlot.px).padding(start = 10.px), contentAlignment = Alignment.CenterEnd) {
                Text(stringResource(R.string.live_mark), style = XtraType.bold(timeSize), color = XtraColors.Live, maxLines = 1, modifier = Modifier.testTag("live-mark"))
            }
        }
    }
}
