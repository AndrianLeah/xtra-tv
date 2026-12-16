package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.requestFocus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SidePanelTest {
    @get:Rule val compose = createComposeRule()

    /** In the player, Down past a panel's last row used to land on the controls under it, with the panel still open. */
    @Test
    fun downPastTheLastRowStaysInThePanel() {
        compose.setContent {
            XtraTvTheme {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.align(Alignment.BottomStart).size(40.px).testTag("below").focusable())
                    SidePanel("Panel", Modifier.align(Alignment.TopEnd)) {
                        repeat(3) { Box(Modifier.size(100.px, 60.px).testTag("row$it").focusable()) }
                    }
                }
            }
        }
        compose.onNodeWithTag("row2").requestFocus()
        compose.onNodeWithTag("row2").performKeyInput { pressKey(Key.DirectionDown) }
        compose.onNodeWithTag("row2").assertIsFocused()
    }

    /** 479 px wide, its title 28 px from the side and 64 px from the top. */
    @Test
    fun theTitleSitsInsideThePadding() {
        compose.setContent { XtraTvTheme { Box(Modifier.fillMaxSize()) { SidePanel("Panel", Modifier.align(Alignment.TopStart).testTag("panel")) { } } } }
        compose.onNodeWithTag("panel").assertWidthIsEqualTo(479.px)
        val title = compose.onNodeWithText("Panel").getUnclippedBoundsInRoot()
        assertEquals("from the side", 28.px.value, title.left.value, 0.01f)
        assertEquals("from the top", 64.px.value, title.top.value, 0.01f)
    }
}
