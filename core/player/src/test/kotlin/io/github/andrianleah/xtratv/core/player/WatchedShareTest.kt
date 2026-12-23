package io.github.andrianleah.xtratv.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchedShareTest {
    @Test
    fun theShareIsHowFarTheVideoWasLeft() = assertEquals(0.25f, watchedShare(150_000, lengthSeconds = 600)!!, 0.0001f)

    @Test
    fun noLengthHasNoShare() = assertNull(watchedShare(1_000, lengthSeconds = 0))

    @Test
    fun aPositionPastTheEndIsAWholeVideo() = assertEquals(1f, watchedShare(900_000, lengthSeconds = 600)!!, 0f)
}
