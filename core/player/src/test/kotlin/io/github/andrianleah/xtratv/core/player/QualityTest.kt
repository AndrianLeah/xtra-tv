package io.github.andrianleah.xtratv.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class QualityTest {
    @Test
    fun labelsMatchMockup() {
        val qualities = listOf(Quality(1080, 60f), Quality(720, 60f), Quality(720, 30f), Quality(480, 30f), Quality(360, 30f), Quality(160, 30f))

        assertEquals(listOf("1080p60", "720p60", "720p30", "480p", "360p", "160p"), qualityLabels(qualities))
    }
}
