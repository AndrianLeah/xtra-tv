package io.github.andrianleah.xtratv.feature.player.chat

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

    @Test
    fun besideShrinksTheVideoLeftOfTheColumn() {
        assertEquals(VideoFrame(0, 135, 1440, 810), videoFrame(ChatPosition.Beside, shown = true))
        assertEquals(full, videoFrame(ChatPosition.OverSeeThrough, shown = true))
        assertEquals(full, videoFrame(ChatPosition.OverSolid, shown = true))
        assertEquals(full, videoFrame(ChatPosition.Beside, shown = false))
    }

    @Test
    fun chatStartsBesideAndShown() {
        assertEquals(ChatPosition.Beside, ChatSettings.position.default)
        assertEquals(true, ChatSettings.shown.default)
    }
}
