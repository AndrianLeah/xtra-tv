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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.height
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
                        GroupRow("a", {}, Modifier.testTag("a"), last = false)
                        GroupRow("b", {}, Modifier.testTag("b"), first = false, last = false)
                        GroupRow("c", {}, Modifier.testTag("c"), first = false)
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

    /** At 2 px to a dp, a pixel 9 in from the corner is inside a 24 radius and outside a 40 one. */
    @Test
    fun groupEndsAreLarge() {
        var row = Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                row = MaterialTheme.colorScheme.surfaceContainer
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    RowGroup("Chat", Modifier.width(XtraTheme.size.panelWidth)) {
                        GroupRow("a", {}, Modifier.testTag("a"), last = false)
                        GroupRow("b", {}, Modifier.testTag("b"), first = false, last = false)
                        GroupRow("c", {}, Modifier.testTag("c"), first = false)
                    }
                }
            }
        }
        val image = compose.onNodeWithTag("a").captureToImage().toPixelMap()
        assertEquals(row, image[9, 9])
    }

    @Test
    fun aLoneRowIsRoundAtBothEnds() {
        var row = Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                row = MaterialTheme.colorScheme.surfaceContainer
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    GroupRow("a", {}, Modifier.width(XtraTheme.size.panelWidth).testTag("a"))
                }
            }
        }
        val image = compose.onNodeWithTag("a").captureToImage().toPixelMap()
        assertNotEquals(row, image[6, 6])
        assertNotEquals(row, image[6, image.height - 1 - 6])
    }

    @Test
    fun aRowSaysIfItIsTheChosenOne() {
        compose.setContent {
            XtraTvTheme {
                RowGroup(null, Modifier.width(XtraTheme.size.panelWidth)) {
                    GroupRow("a", {}, Modifier.testTag("a"), trailing = RowTrailing.Chosen, last = false)
                    GroupRow("b", {}, Modifier.testTag("b"), selected = false, first = false)
                }
            }
        }
        compose.onNodeWithTag("a").assertIsSelected()
        compose.onNodeWithTag("b").assertIsNotSelected()
    }

    @Test
    fun aSwitchRowSaysItsState() {
        var on by mutableStateOf(false)
        compose.setContent {
            XtraTvTheme { GroupRow("Chat", { on = !on }, Modifier.testTag("s").width(XtraTheme.size.panelWidth), trailing = RowTrailing.Switch(on)) }
        }
        compose.onNodeWithTag("s").assertIsOff()
        compose.onNodeWithTag("s").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        compose.onNodeWithTag("s").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("s").assertIsOn()
    }

    /**
     * A recent search: the search icon before the title, the search field's size, `row-x` in and `icon-label` from the
     * title; in the meta colour at rest and in the focused row's text colour when it has the focus. Rows without one have none.
     */
    @Test
    fun aRowShowsItsIcon() {
        val focus = FocusRequester()
        compose.setContent {
            TvKeys {
                XtraTvTheme {
                    RowGroup(null, Modifier.width(XtraTheme.size.panelWidth)) {
                        GroupRow("minecraft", {}, Modifier.testTag("with").focusRequester(focus), icon = R.drawable.ic_search, last = false)
                        GroupRow("chess", {}, Modifier.testTag("without"), first = false)
                    }
                }
            }
        }
        compose.onAllNodesWithTag("row-icon", useUnmergedTree = true).assertCountEquals(1)
        val icon = compose.onNodeWithTag("row-icon", useUnmergedTree = true).assertWidthIsEqualTo(36.px).assertHeightIsEqualTo(36.px)
        val row = compose.onNodeWithTag("with").getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("minecraft", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val bounds = icon.getUnclippedBoundsInRoot()
        assertEquals("the row's padding to the icon", 36.px.value, (bounds.left - row.left).value, 0.5f)
        assertEquals("the icon to the title", 16.px.value, (title.left - bounds.right).value, 0.5f)
        assertTrue("at rest, in the meta colour", icon.drawsIn(XtraTheme.colors.onSurfaceMeta))

        compose.runOnIdle { focus.requestFocus() }
        compose.waitForIdle()
        assertTrue("focused, in the row's text colour", icon.drawsIn(XtraColorScheme.onPrimaryContainer))
        assertFalse("focused, no longer in the meta colour", icon.drawsIn(XtraTheme.colors.onSurfaceMeta))
    }

    /** Whether some pixel of the node is exactly [color]: an icon's stroke, 3 px wide here, has whole pixels in its tint. */
    private fun SemanticsNodeInteraction.drawsIn(color: Color): Boolean {
        val image = captureToImage().toPixelMap()
        return (0 until image.width).any { x -> (0 until image.height).any { y -> image[x, y] == color } }
    }

    /** A long single word is never broken in the middle: the title keeps its line and the value, which comes second, ends in an ellipsis (Polish "Automatyczna" beside "teraz 720p60"). */
    @Test
    fun aTitleStaysWholeAndTheValueGivesWay() {
        val title = "A".repeat(12)
        compose.setContent {
            XtraTvTheme {
                RowGroup(null, Modifier.width(XtraTheme.size.panelWidth)) {
                    GroupRow(title, {}, Modifier.testTag("row"), value = "V".repeat(80), trailing = RowTrailing.Chosen, panel = true)
                }
            }
        }
        val title0 = compose.onNodeWithText(title, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val value = compose.onNodeWithTag("row-value", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val row = compose.onNodeWithTag("row").getUnclippedBoundsInRoot()
        assertEquals("one line: 36 px", 18f, title0.height.value, 0.5f)
        assertTrue("the value is inside the row: ${value.right} of ${row.right}", value.right <= row.right)
        assertTrue("the value starts after the title", value.left >= title0.right)
    }
}
