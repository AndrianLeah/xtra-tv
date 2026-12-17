package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChannelTileTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun showsNameAndStatus() {
        compose.setContent {
            XtraTvTheme {
                ChannelTile("LunaPlays", null, "FF90B3", "lunaplays", "4.2K watching", live = true, onClick = {})
            }
        }

        compose.onNodeWithText("LunaPlays").assertExists()
        compose.onNodeWithText("4.2K watching").assertExists()
    }

    @Test
    fun aPressCallsOnClick() {
        val focus = FocusRequester()
        var clicks by mutableStateOf(0)
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            XtraTvTheme {
                ChannelTile("LunaPlays", null, null, "lunaplays", "Offline", live = false, onClick = { clicks++ }, modifier = Modifier.testTag("tile").focusRequester(focus))
            }
        }
        compose.runOnIdle {
            inputMode.requestInputMode(InputMode.Keyboard)
            focus.requestFocus()
        }
        compose.onNodeWithTag("tile").performKeyInput { pressKey(Key.DirectionCenter) }

        compose.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun takesFocus() {
        val focus = FocusRequester()
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            XtraTvTheme {
                ChannelTile("LunaPlays", null, "FF90B3", "lunaplays", "Offline", live = false, onClick = {}, modifier = Modifier.testTag("tile").focusRequester(focus))
            }
        }
        compose.runOnIdle {
            inputMode.requestInputMode(InputMode.Keyboard)
            focus.requestFocus()
        }

        compose.onNodeWithTag("tile").assertIsFocused()
    }
}
