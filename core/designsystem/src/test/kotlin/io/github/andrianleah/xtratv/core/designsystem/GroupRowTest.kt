package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One row for the settings and the panels (docs, `xtra.size.row`): 88 or 80 high, in a group round at its ends and tight inside. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class GroupRowTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun rowIs88AndPanelRowIs80() {
        compose.setContent {
            XtraTvTheme {
                RowGroup(null, Modifier.width(XtraTheme.size.panelWidth)) {
                    GroupRow("Settings", {}, Modifier.testTag("row"))
                    GroupRow("Quality", {}, Modifier.testTag("panel"), panel = true)
                }
            }
        }
        compose.onNodeWithTag("row").assertHeightIsEqualTo(88.px)
        compose.onNodeWithTag("panel").assertHeightIsEqualTo(80.px)
    }

    @Test
    fun chevronFollowsTheValue() {
        compose.setContent {
            XtraTvTheme {
                RowGroup(null, Modifier.width(XtraTheme.size.dialogWidth)) {
                    GroupRow("Language", {}, value = "English", trailing = RowTrailing.Chevron)
                }
            }
        }
        val value = compose.onNodeWithTag("row-value", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val chevron = compose.onNodeWithTag("row-chevron", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("$value then $chevron", chevron.left >= value.right)
        compose.onNodeWithTag("row-chevron", useUnmergedTree = true).assertWidthIsEqualTo(30.px)
    }

    @Test
    fun switchThumbMoves() {
        var on by mutableStateOf(false)
        compose.setContent {
            XtraTvTheme {
                RowGroup(null, Modifier.width(XtraTheme.size.dialogWidth)) {
                    GroupRow("Chat", { on = !on }, Modifier.testTag("row"), trailing = RowTrailing.Switch(on))
                }
            }
        }
        compose.onNodeWithTag("switch-track", useUnmergedTree = true).assertWidthIsEqualTo(84.px).assertHeightIsEqualTo(48.px)
        compose.onNodeWithTag("switch-thumb", useUnmergedTree = true).assertWidthIsEqualTo(28.px).assertHeightIsEqualTo(28.px)
        val off = compose.onNodeWithTag("switch-thumb", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("row").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("switch-thumb", useUnmergedTree = true).assertWidthIsEqualTo(36.px).assertHeightIsEqualTo(36.px)
        assertTrue(compose.onNodeWithTag("switch-thumb", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.left > off.left)
    }

    /** At 2 px to a dp, a pixel 6 in from the corner is inside a 12 radius and outside a 40 one. */
    @Test
    fun groupEndsAreRound() {
        var row = Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                row = MaterialTheme.colorScheme.surfaceContainer
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    RowGroup("Chat", Modifier.width(XtraTheme.size.panelWidth)) {
                        GroupRow("a", {}, Modifier.testTag("a"))
                        GroupRow("b", {}, Modifier.testTag("b"))
                        GroupRow("c", {}, Modifier.testTag("c"))
                    }
                }
            }
        }
        fun corner(tag: String, bottom: Boolean): Color {
            val image = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            return image[6, if (bottom) image.height - 1 - 6 else 6]
        }
        assertNotEquals("top of the first", row, corner("a", bottom = false))
        assertEquals("bottom of the first", row, corner("a", bottom = true))
        assertEquals("top of the middle", row, corner("b", bottom = false))
        assertEquals("bottom of the middle", row, corner("b", bottom = true))
        assertEquals("top of the last", row, corner("c", bottom = false))
        assertNotEquals("bottom of the last", row, corner("c", bottom = true))
    }
}
