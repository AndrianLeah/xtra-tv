package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.SavedStateHandle
import com.github.andreyasadchy.xtra.player.hls.AdLog
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The whole player screen with a fake player: what the remote's keys do. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PlayerScreenTest {
    @get:Rule val compose = createComposeRule()

    private val zaps = mutableListOf<PlayerRoute>()
    private val list = ZapList(listOf("anna", "luna", "zoe").map { ZapEntry(it, it, null) }, "luna")

    private fun show(store: MemorySettingsStore = MemorySettingsStore(), sessions: WatchSessions = quietSessions) {
        val viewModel = PlayerViewModel(
            SavedStateHandle(mapOf("login" to "luna", "zap" to list.encode())), FakeResolver(MasterResult.Ready("https://usher/luna.m3u8")),
            StreamInfoSource { watchedStream }, FakePlayer(), store, ChatEventSource { emptyFlow() }, EmoteCatalog(emptySet()),
            BadgeSource { emptyList() }, FakeRecordings(Recording.None), AdLog { _, _ -> }, sessions,
        )
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { PlayerScreen(onLeave = {}, onChannel = {}, onZap = { zaps += it }, viewModel = viewModel) }
        }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** Andrian: "sennò si rischia di cambiare stream per sbaglio". */
    @Test
    fun hiddenControlsLeftAndRightDoNotZap() {
        show()
        compose.onNodeWithContentDescription("Next stream: zoe").assertDoesNotExist()
        press(Key.DirectionRight)
        compose.onNodeWithContentDescription("Next stream: zoe").assertExists()
        press(Key.DirectionRight)
        press(Key.DirectionLeft)
        assertTrue("only the controls were shown", zaps.isEmpty())
    }

    @Test
    fun anArrowOpensItsStream() {
        show()
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        assertEquals(listOf("zoe"), zaps.map { it.login })
    }
}
