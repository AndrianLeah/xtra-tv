package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatLayoutTest {
    private val full = VideoFrame(0, 0, 1920, 1080)

    /** With animation off every emote is a still image; with it on, only the newest lines move (2 GB RAM). */
    @Test
    fun emotesAnimateOnlyWhenSwitchedOnAndNew() {
        assertEquals(true, emoteAnimates(switchedOn = true, lineFromNewest = 0))
        assertEquals(false, emoteAnimates(switchedOn = true, lineFromNewest = 25))
        assertEquals(false, emoteAnimates(switchedOn = false, lineFromNewest = 0))
    }

    /** The design's frames: the normal chat's video from 120 to 930, above the bar's row at 932 (frames "Player — live bar: …, chat beside"). */
    @Test
    fun besideShrinksTheVideoLeftOfTheColumn() {
        assertEquals(VideoFrame(0, 120, 1440, 810), videoFrame(ChatPosition.Beside, shown = true))
        assertEquals(full, videoFrame(ChatPosition.OverSeeThrough, shown = true))
        assertEquals(full, videoFrame(ChatPosition.OverSolid, shown = true))
        assertEquals(full, videoFrame(ChatPosition.Beside, shown = false))
    }

    @Test
    fun frameFollowsSideAndWidth() {
        assertEquals(VideoFrame(0, 120, 1440, 810), videoFrame(ChatPosition.Beside, true, ChatSide.Right, ChatWidth.Normal))
        assertEquals(VideoFrame(480, 120, 1440, 810), videoFrame(ChatPosition.Beside, true, ChatSide.Left, ChatWidth.Normal))
        // The narrow chat's taller video ends where the normal one does, above the bar; the wide one's, centred, ends above it already.
        assertEquals(VideoFrame(0, 66, 1536, 864), videoFrame(ChatPosition.Beside, true, ChatSide.Right, ChatWidth.Narrow))
        assertEquals(VideoFrame(0, 162, 1344, 756), videoFrame(ChatPosition.Beside, true, ChatSide.Right, ChatWidth.Wide))
        assertEquals(full, videoFrame(ChatPosition.OverSolid, true, ChatSide.Left, ChatWidth.Wide))
        assertEquals(full, videoFrame(ChatPosition.Beside, false, ChatSide.Left, ChatWidth.Wide))
    }

    /** What the chat leaves of the video: beside it, the video's frame; over it, the screen less the column; hidden, the screen. */
    @Test
    fun theClearPartLeavesTheColumnOut() {
        assertEquals(videoFrame(ChatPosition.Beside, true, ChatSide.Left, ChatWidth.Wide), clearOfChat(beside = true, chatShown = true, ChatSide.Left, 576))
        assertEquals(VideoFrame(576, 0, 1344, 1080), clearOfChat(beside = false, chatShown = true, ChatSide.Left, 576))
        assertEquals(VideoFrame(0, 0, 1536, 1080), clearOfChat(beside = false, chatShown = true, ChatSide.Right, 384))
        assertEquals(full, clearOfChat(beside = false, chatShown = false, ChatSide.Left, 576))
    }

    @Test
    fun sizesFollowTheOptions() {
        assertEquals(26, ChatTextSize.Large.px)
        assertEquals(28, EmoteSize.Small.px)
        assertEquals(40, EmoteSize.Medium.px)
        assertEquals(56, EmoteSize.Large.px)
        assertEquals(24, LineSpacing.Relaxed.px)
        assertEquals(true, shadedRow(seq = 1, alternate = true))
        assertEquals(false, shadedRow(seq = 2, alternate = true))
        assertEquals(false, shadedRow(seq = 1, alternate = false))
    }

    @Test
    fun chatStartsBesideAndShown() {
        assertEquals(ChatPosition.Beside, ChatSettings.position.default)
        assertEquals(true, ChatSettings.shown.default)
    }
}
