package io.github.andrianleah.xtratv.feature.player.shared

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The player's Chat panel is the same list of chat options as Settings, so a slower TV can change them while watching. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChatOptionsPanelTest {
    @get:Rule val compose = createComposeRule()

    private val store = MemorySettingsStore()

    private fun show() = compose.setContent { XtraTvTheme { ChatOptionsPanel(store, Modifier) } }

    @Test
    fun panelListsTheChatOptions() {
        show()
        compose.onNodeWithTag("setting-chat.shown").assertExists()
        compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag("setting-chat.textSize"))
        compose.onNodeWithTag("setting-chat.textSize").assertExists()
        compose.onNode(hasScrollAction()).performScrollToNode(hasTestTag("setting-chat.bots"))
        compose.onNodeWithTag("setting-chat.bots").assertExists()
    }

    @Test
    fun positionRowMovesToTheNextPosition() {
        show()
        compose.onNodeWithTag("setting-chat.position").performClick()
        compose.waitForIdle()
        assertEquals(ChatPosition.OverSeeThrough, runBlocking { store.flow(ChatSettings.position).first() })
    }
}
