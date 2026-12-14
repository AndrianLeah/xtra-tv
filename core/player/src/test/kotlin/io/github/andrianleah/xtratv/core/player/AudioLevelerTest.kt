package io.github.andrianleah.xtratv.core.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AudioLevelerTest {
    @Test
    fun theStartingValues() {
        val config = DynamicsLeveler.config()
        for (channel in 0 until 2) {
            val band = config.getMbcBandByChannelIndex(channel, 0)
            assertTrue(band.isEnabled)
            assertEquals(-24f, band.threshold)
            assertEquals(3f, band.ratio)
            assertEquals(10f, band.attackTime)
            assertEquals(200f, band.releaseTime)
            assertEquals(6f, band.postGain)
            val limiter = config.getLimiterByChannelIndex(channel)
            assertTrue(limiter.isEnabled)
            assertEquals(-1f, limiter.threshold)
            assertEquals(10f, limiter.ratio)
        }
    }
}
