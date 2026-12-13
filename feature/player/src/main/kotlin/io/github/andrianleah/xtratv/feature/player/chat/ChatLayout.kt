package io.github.andrianleah.xtratv.feature.player.chat

/** Where the video goes on the 1920×1080 mockup screen, in mockup px. */
data class VideoFrame(val x: Int, val y: Int, val width: Int, val height: Int)

/** Beside the chat, the video shrinks to the 1440 px left of the chat column, 16:9 and centred; otherwise full size. */
fun videoFrame(position: ChatPosition, shown: Boolean): VideoFrame =
    if (shown && position == ChatPosition.Beside) VideoFrame(0, (1080 - 810) / 2, 1440, 810) else VideoFrame(0, 0, 1920, 1080)

/** Width of the chat column, in mockup px. */
const val CHAT_WIDTH = 480
