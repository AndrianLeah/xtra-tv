package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.SavedStateHandle
import com.github.andreyasadchy.xtra.player.hls.AdLog
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.ChatHistorySource
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pairs 37, 38, 71: the chat over the video draws above the bottom scrim, so its lower lines stay as bright as its top. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PlayerChatOverTest {
    @get:Rule val compose = createComposeRule()

    private fun show(position: ChatPosition) {
        val store = MemorySettingsStore()
        runBlocking { store.set(ChatSettings.position, position) }
        val viewModel = PlayerViewModel(
            SavedStateHandle(mapOf("login" to "luna")), FakeResolver(MasterResult.Ready("https://usher/luna.m3u8")),
            StreamInfoSource { watchedStream }, FakePlayer(), store, ChatEventSource { emptyFlow() }, ChatHistorySource { emptyList() }, noEmotes(),
            BadgeSource { emptyList() }, FakeRecordings(Recording.None), AdLog { _, _ -> }, quietSessions, FakeFollows(), PendingFollows(), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { PlayerScreen(onLeave = {}, onChannel = {}, onZap = {}, viewModel = viewModel) }
        }
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
    }

    @Test
    fun theSolidChatKeepsItsColourToTheLastRow() {
        show(ChatPosition.OverSolid)
        val image = compose.onRoot().captureToImage().toPixelMap()
        // Where the scrim is darkest (the bottom edge), inside the chat column.
        val bottom = image[1700, 1070].compositeOver(Color.Black)
        val top = image[1700, 500].compositeOver(Color.Black)
        assertEquals("the column's bottom is as bright as its middle", top, bottom)
    }
}
