package io.github.andrianleah.xtratv.feature.player.chat

import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.mockupPx

/** Where the video goes on the 1920×1080 mockup screen, in mockup px. */
data class VideoFrame(val x: Int, val y: Int, val width: Int, val height: Int) {
    /** What lies to the right of the frame on the 1920-wide screen, in mockup px: the chat, where it covers the video's right side. */
    val chatOnTheRight: Int get() = 1920 - (x + width)
}

private val Screen = VideoFrame(0, 0, 1920, 1080)

/** The video's height beside a chat column [chatWidth] mockup px wide: 16:9 in the width the column leaves. */
private fun besideHeight(chatWidth: Int): Int = (1920 - chatWidth) * 9 / 16

/**
 * Where the video's top is beside a chat column [chatWidth] mockup px wide: the height of the band above it. Centred,
 * unless that would bring its bottom past `player-video-end`, above the bar's row: then it ends there (the design's
 * frames: the normal chat's video from 120 to 930; the narrow chat's, taller, is raised to end there too).
 */
fun videoTop(chatWidth: Int): Int = minOf((1080 - besideHeight(chatWidth)) / 2, XtraTheme.space.playerVideoEnd.mockupPx - besideHeight(chatWidth))

/** Beside the chat, the video shrinks to the space the column leaves on the other side (16:9, at [videoTop]); over the video or hidden, it is full size. */
fun videoFrame(position: ChatPosition, shown: Boolean, side: ChatSide = ChatSide.Right, width: ChatWidth = ChatWidth.Normal): VideoFrame =
    if (!shown || position != ChatPosition.Beside) Screen else clearOfChat(beside = true, chatShown = true, side, width.px)

/**
 * The part of the screen where the video shows and the chat does not lie, in mockup px: beside the chat ([beside]), the
 * video's frame; under a chat over the video, the screen less the column ([chatWidth] on [side]); with no chat, the
 * screen. What is placed on the video (its controls, the points, the chips) keeps to it.
 */
fun clearOfChat(beside: Boolean, chatShown: Boolean, side: ChatSide, chatWidth: Int): VideoFrame {
    if (!chatShown) return Screen
    val x = if (side == ChatSide.Left) chatWidth else 0
    return if (beside) VideoFrame(x, videoTop(chatWidth), 1920 - chatWidth, besideHeight(chatWidth)) else VideoFrame(x, 0, 1920 - chatWidth, 1080)
}
