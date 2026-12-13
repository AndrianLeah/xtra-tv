package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class InfoPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun channelButtonOpensTheChannelPage() {
        var opened: String? = null
        val info = LiveStream("1", "luna", "Luna", null, "title", "Chess", 10, null, null)
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { InfoPanel(info, onChannel = { opened = it }, modifier = Modifier) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Channel").assertIsFocused().performClick()
        assertEquals("luna", opened)
    }
}
