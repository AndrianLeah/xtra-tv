package io.github.andrianleah.xtratv.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class QualityTest {
    @Test
    fun labelsMatchMockup() {
        val qualities = listOf(Quality(1080, 60f), Quality(720, 60f), Quality(720, 30f), Quality(480, 30f), Quality(360, 30f), Quality(160, 30f))

        assertEquals(listOf("1080p60", "720p60", "720p30", "480p", "360p", "160p"), qualities.map { qualityLabel(it, qualities) })
    }

    /** A chosen quality is named by itself: nothing is known yet, or the recording has not got it. */
    @Test
    fun aQualityOutsideTheListHasItsOwnName() {
        assertEquals("720p60", qualityLabel(Quality(720, 60f), emptyList()))
        assertEquals("480p", qualityLabel(Quality(480, 30f), emptyList()))
        assertEquals("720p60", qualityLabel(Quality(720, 60f), listOf(Quality(1080, 60f), Quality(720, 30f))))
        assertEquals("720p30", qualityLabel(Quality(720, 30f), listOf(Quality(1080, 60f), Quality(720, 60f))))
    }
}
