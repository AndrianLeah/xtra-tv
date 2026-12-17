package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.StoryboardSource
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.core.twitch.VideoDetailsSource
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import io.github.andrianleah.xtratv.core.twitch.VodResolver
import io.github.andrianleah.xtratv.core.twitch.VodResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class VodScreenTest {
    @get:Rule val compose = createComposeRule()

    private class Player : LiveStreamPlayer {
        var position = 0L
        override val adState = MutableStateFlow<AdState>(AdState.Clean)
        override val qualities = MutableStateFlow<List<Quality>>(emptyList())
        override val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        override val mediaPlayer = null
        override val paused = MutableStateFlow(false)
        override fun play(channel: String, masterUrl: String) = Unit
        var vods = 0
        override fun playVod(url: String, startMs: Long) { position = startMs; vods++ }
        override fun playClip(url: String) = Unit
        override fun playRecording(url: String, behindLiveMs: Long) = Unit
        override fun behindLiveMs() = 0L
        override fun stop() = Unit
        override fun selectQuality(quality: Quality?) = Unit
        override fun positionMs() = position
        override fun durationMs() = 3_600_000L
        override fun seekBy(deltaMs: Long) { position += deltaMs }
        override fun togglePause() = Unit
    }

    /**
     * The video ends while the controls show; when they hide 5 s later, focus must stay on the end screen's button
     * (on the emulator it went back to the screen, with no button focused).
     */
    @Test
    fun theEndScreenKeepsItsFocusWhenTheControlsHide() {
        val player = Player()
        val details = VideoDetails(Video("1", "Day 2", 3_600, null, 18_000, null, "luna", "Luna"), "", null, null, null)
        val vm = VodViewModel(
            SavedStateHandle(mapOf("videoId" to "1", "login" to "luna")), VodResolver { VodResult.Ready("https://usher.test/vod/1.m3u8") },
            VideoDetailsSource { details }, StoryboardSource { null },
            object : ResumePositions {
                override suspend fun get(videoId: String): Long? = null
                override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
            },
            player, MemorySettingsStore(), VodCommentsSource { _, _ -> emptyList() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() },
        )
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { VodScreen(onLeave = {}, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()

        player.position = 3_600_000
        player.ended.tryEmit(Unit)
        compose.mainClock.advanceTimeBy(7_000)
        compose.waitForIdle()

        compose.onNodeWithText("Back to Luna").assertIsFocused()
    }

    /** Info -> Channel takes the screen out of composition, Back brings it in again: the video plays again. */
    @Test
    fun backFromAnotherScreenPlaysAgain() {
        val player = Player()
        val details = VideoDetails(Video("1", "Day 2", 3_600, null, 18_000, null, "luna", "Luna"), "", null, null, null)
        val vm = VodViewModel(
            SavedStateHandle(mapOf("videoId" to "1", "login" to "luna")), VodResolver { VodResult.Ready("https://usher.test/vod/1.m3u8") },
            VideoDetailsSource { details }, StoryboardSource { null },
            object : ResumePositions {
                override suspend fun get(videoId: String): Long? = null
                override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
            },
            player, MemorySettingsStore(), VodCommentsSource { _, _ -> emptyList() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() },
        )
        val shown = mutableStateOf(true)
        compose.setContent {
            XtraTvTheme { if (shown.value) VodScreen(onLeave = {}, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        assertEquals(1, player.vods)
        shown.value = false
        compose.waitForIdle()
        shown.value = true
        compose.waitForIdle()
        assertEquals(2, player.vods)
    }
}
