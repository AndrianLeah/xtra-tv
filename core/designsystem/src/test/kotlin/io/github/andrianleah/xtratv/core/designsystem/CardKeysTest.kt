package io.github.andrianleah.xtratv.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

/** The grids' keys of a video, a clip and a channel: the same strings every screen has used as their test tags. */
class CardKeysTest {
    @Test
    fun aVideosKeyIsItsId() = assertEquals("video-1", videoKey("1"))

    @Test
    fun aClipsKeyIsItsSlug() = assertEquals("clip-Abc", clipKey("Abc"))

    @Test
    fun aChannelsKeyIsItsLogin() = assertEquals("channel-x", channelKey("x"))
}
