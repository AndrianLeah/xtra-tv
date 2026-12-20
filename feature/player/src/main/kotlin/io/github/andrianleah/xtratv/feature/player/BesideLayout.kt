package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame

/**
 * Beside the chat, live streams and past broadcasts alike (mockups "Player · chat beside video" and "Past broadcast —
 * chat Wide"): the badge and the [title] in a row above the [video], at `player-title-top`; under the bar, in the band
 * at `player-band` a regular button high, the channel's block ([info], a `PlayerInfo`) and the [buttons] on one centre
 * line, the block given what the buttons leave.
 *
 * When that room (the video's width less `player-info-beside`, `player-margin`, `player-title-gap` and the buttons) is
 * narrower than the block needs to show the channel's name whole, the block moves as it is, at the same x and as wide as
 * the bottom row (a longer name still ends inside the video), above the title row: the two, `player-info-above-gap`
 * apart, centred in the band above the video and never nearer the screen's top than `player-info-above-top`. At today's
 * tokens the floor wins at every width: the stack starts at 16, and beside the narrow and the normal chat, whose band
 * is shorter than the two, it lies on the video's top, as it may while the controls show. The buttons, alone, are
 * centred under the video.
 * The language, the chat's width and the number of buttons decide it, measured as they are on the screen.
 *
 * [video] is the video's frame, in mockup px; [info] lays the block out with the modifier it is given, and [buttons] is
 * one layout (the group, or the group and the heart in a row). One layout measures the three pieces, each composed
 * once: moving the block only places it elsewhere, so the buttons keep their focus.
 */
@Composable
internal fun BesideControls(video: VideoFrame, title: @Composable RowScope.() -> Unit, info: @Composable (Modifier) -> Unit, buttons: @Composable () -> Unit) {
    val space = XtraTheme.space
    val size = XtraTheme.size
    Layout(
        contents = listOf(
            {
                // The badge is the row's tallest item: the title's line is lower, and is centred on it.
                Row(
                    Modifier.heightIn(min = size.liveBadge).testTag("title-row"),
                    horizontalArrangement = Arrangement.spacedBy(space.playerTitleGap), verticalAlignment = Alignment.CenterVertically, content = title,
                )
            },
            { info(Modifier.testTag("channel-block")) },
            buttons,
        ),
        modifier = Modifier.fillMaxSize(),
    ) { (titleRow, block, group), constraints ->
        val videoLeft = video.x.px.roundToPx()
        val videoWidth = video.width.px.roundToPx()
        val blockLeft = videoLeft + space.playerInfoBeside.roundToPx()
        // The bottom row's width: from the block's start to the margin before the video's end.
        val rowWidth = videoWidth - space.playerInfoBeside.roundToPx() - space.playerMargin.roundToPx()
        val bandTop = space.playerBand.roundToPx()
        val bandHeight = size.controlRegular.roundToPx()
        val buttonsPlaced = group.single().measure(Constraints(maxWidth = rowWidth, maxHeight = bandHeight))
        val room = rowWidth - space.playerTitleGap.roundToPx() - buttonsPlaced.width
        // PlayerInfo's widest is the picture, the gap and the name on one line: the lines under the name are cut instead.
        val moved = block.single().maxIntrinsicWidth(Constraints.Infinity) > room
        val blockPlaced = block.single().measure(Constraints.fixedWidth(if (moved) rowWidth else room))
        // The title row takes the width the video leaves: the video's less the page margin.
        val titlePlaced = titleRow.single().measure(Constraints.fixedWidth(videoWidth - space.page.roundToPx()))
        val titleLeft = videoLeft + space.playerMargin.roundToPx()
        val buttonsTop = bandTop + (bandHeight - buttonsPlaced.height) / 2
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (moved) {
                val gap = space.playerInfoAboveGap.roundToPx()
                val both = blockPlaced.height + gap + titlePlaced.height
                val top = maxOf(space.playerInfoAboveTop.roundToPx(), (video.y.px.roundToPx() - both) / 2)
                blockPlaced.place(blockLeft, top)
                titlePlaced.place(titleLeft, top + blockPlaced.height + gap)
                buttonsPlaced.place(videoLeft + (videoWidth - buttonsPlaced.width) / 2, buttonsTop)
            } else {
                titlePlaced.place(titleLeft, space.playerTitleTop.roundToPx())
                // The picture is taller than the band: the block is centred on it.
                blockPlaced.place(blockLeft, bandTop + (bandHeight - blockPlaced.height) / 2)
                buttonsPlaced.place(blockLeft + rowWidth - buttonsPlaced.width, buttonsTop)
            }
        }
    }
}
