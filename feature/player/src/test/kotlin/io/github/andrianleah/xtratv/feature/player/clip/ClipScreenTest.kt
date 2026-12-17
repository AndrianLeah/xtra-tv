package io.github.andrianleah.xtratv.feature.player.clip

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackSource
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ClipScreenTest {
    @get:Rule val compose = createComposeRule()

    private class Player : LiveStreamPlayer {
        var clips = 0
        override val adState = MutableStateFlow<AdState>(AdState.Clean)
        override val qualities = MutableStateFlow<List<Quality>>(emptyList())
        override val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        override val mediaPlayer = null
        override val paused = MutableStateFlow(false)
        override fun play(channel: String, masterUrl: String) = Unit
        override fun playVod(url: String, startMs: Long) = Unit
        override fun playClip(url: String) { clips++ }
        override fun playRecording(url: String, behindLiveMs: Long) = Unit
        override fun behindLiveMs() = 0L
        override fun stop() = Unit
        override fun selectQuality(quality: Quality?) = Unit
        override fun positionMs() = 0L
        override fun durationMs() = 30_000L
        override fun seekBy(deltaMs: Long) = Unit
        override fun togglePause() = Unit
    }

    /** Info -> Channel takes the screen out of composition, Back brings it in again: the clip plays again. */
    @Test
    fun backFromAnotherScreenPlaysAgain() {
        val player = Player()
        val playback = ClipPlayback(
            "https://clips.test/a.mp4", Clip("a", "that jump", 30, 8_100, "kairo_tv", null, "2026-12-10T20:00:00Z", "luna", "Luna"), null, null,
        )
        val vm = ClipViewModel(SavedStateHandle(mapOf("slug" to "a", "login" to "luna")), ClipPlaybackSource { playback }, player)
        val shown = mutableStateOf(true)
        compose.setContent {
            XtraTvTheme { if (shown.value) ClipScreen(onLeave = {}, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        assertEquals(1, player.clips)
        shown.value = false
        compose.waitForIdle()
        shown.value = true
        compose.waitForIdle()
        assertEquals(2, player.clips)
    }
}
