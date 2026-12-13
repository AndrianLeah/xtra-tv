package io.github.andrianleah.xtratv.feature.player.chat

/** Where the video goes on the 1920×1080 mockup screen, in mockup px. */
data class VideoFrame(val x: Int, val y: Int, val width: Int, val height: Int)

/**
 * Beside the chat, the video shrinks to the space the column leaves on the other side (16:9, centred vertically);
 * over the video or hidden, it is full size.
 */
fun videoFrame(position: ChatPosition, shown: Boolean, side: ChatSide = ChatSide.Right, width: ChatWidth = ChatWidth.Normal): VideoFrame {
    if (!shown || position != ChatPosition.Beside) return VideoFrame(0, 0, 1920, 1080)
    val videoWidth = 1920 - width.px
    val videoHeight = videoWidth * 9 / 16
    return VideoFrame(if (side == ChatSide.Left) width.px else 0, (1080 - videoHeight) / 2, videoWidth, videoHeight)
}
