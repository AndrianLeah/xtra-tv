package io.github.andrianleah.xtratv.feature.player

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Chat panel lets a slower TV switch animated emotes off, next to where chat goes. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChatOptionsPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun animatedEmotesRowSwitchesThemOff() {
        var switched: Boolean? = null
        compose.setContent {
            XtraTvTheme { ChatOptionsPanel(ChatPosition.Beside, animatedEmotes = true, Modifier, onPick = {}, onAnimatedEmotes = { switched = it }) }
        }

        compose.onNodeWithText("Animated emotes").assertExists()
        compose.onNodeWithText("On").assertExists()
        compose.onNodeWithText("Animated emotes").performClick()

        assertEquals(false, switched)
    }
}
