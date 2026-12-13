package io.github.andrianleah.xtratv.feature.player.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatLayoutTest {
    private val full = VideoFrame(0, 0, 1920, 1080)

    @Test
    fun besideShrinksTheVideoLeftOfTheColumn() {
        assertEquals(VideoFrame(0, 135, 1440, 810), videoFrame(ChatPosition.Beside, shown = true))
        assertEquals(full, videoFrame(ChatPosition.OverSeeThrough, shown = true))
        assertEquals(full, videoFrame(ChatPosition.OverSolid, shown = true))
        assertEquals(full, videoFrame(ChatPosition.Beside, shown = false))
    }

    @Test
    fun chatStartsBesideAndShown() {
        val prefs = ChatPrefs()
        assertEquals(ChatPosition.Beside, prefs.position.value)
        assertEquals(true, prefs.shown.value)
    }
}
