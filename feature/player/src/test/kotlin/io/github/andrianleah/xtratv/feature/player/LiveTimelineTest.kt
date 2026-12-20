package io.github.andrianleah.xtratv.feature.player

import com.github.andreyasadchy.xtra.player.hls.AdLog
import io.github.andrianleah.xtratv.core.twitch.Recording
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The live timeline by itself: what it says while behind on the recording. The view model's side is in PlayerViewModelTest. */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveTimelineTest {
    private val events = mutableListOf<String>()
    private val player = FakePlayer()

    /** Live on luna, whose recording is readable, then [stepMs] behind on it. */
    private fun TestScope.behind(stepMs: Long = 10_000): LiveTimeline {
        val timeline = LiveTimeline(
            "luna", player, FakeRecordings(Recording.Readable("2958400574", "rec")), quality = { null }, playing = { true },
            scope = backgroundScope, log = AdLog { name, _ -> events += name },
        )
        timeline.reset()
        timeline.lookUp()
        runCurrent()
        timeline.rewind(stepMs)
        return timeline
    }

    /** Spec 16.5: Back to live while the live can't be opened: a notice, once, for the chip's time; the recording plays on. */
    @Test
    fun backToLiveThatFailsSaysSo() = runTest {
        val timeline = behind()
        assertFalse(timeline.backToLiveFailed.value)

        timeline.liveUnavailable()
        runCurrent()
        assertTrue("the notice shows", timeline.backToLiveFailed.value)
        assertEquals(LivePosition.Behind(BehindReason.Rewind), timeline.position.value)
        assertTrue(events.toString(), "back_to_live_failed" in events)

        advanceTimeBy(LiveTimeline.CHIP_MS - 1); runCurrent()
        assertTrue(timeline.backToLiveFailed.value)
        advanceTimeBy(1); runCurrent()
        assertFalse("then it goes by itself", timeline.backToLiveFailed.value)
    }

    /** A notice still up goes as soon as the live plays again, or a new playback starts. */
    @Test
    fun theNoticeGoesWhenTheLiveComesBack() = runTest {
        val timeline = behind()
        timeline.liveUnavailable()
        runCurrent()
        timeline.wentLive("viewer")
        assertFalse(timeline.backToLiveFailed.value)

        timeline.rewind(10_000)
        timeline.liveUnavailable()
        runCurrent()
        timeline.reset()
        assertFalse(timeline.backToLiveFailed.value)
    }
}
