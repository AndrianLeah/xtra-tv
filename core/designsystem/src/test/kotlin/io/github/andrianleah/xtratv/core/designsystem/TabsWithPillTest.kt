package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockup "Following — Channels tab": a page's tabs, and the pill that opens its choices after them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class TabsWithPillTest {
    @get:Rule val compose = createComposeRule()
    private val pillFocus = FocusRequester()
    private val selectedFocus = FocusRequester()
    private var picked: String? = null

    /** The tabs over a row of [CARDS] cards, [CARD] wide; the pill opens a panel whose Back gives the focus back to the pill. */
    private fun show(pill: String?, selected: String = "Live", tabs: List<String> = listOf("Live", "Videos", "Channels")) {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                var open by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                    Column {
                        TabsWithPill(tabs, { it }, selected, { picked = it }, pill, onPill = { open = true }, pillFocus, selectedFocus)
                        Row { repeat(CARDS) { Box(Modifier.size(CARD.px).testTag("card-$it").focusable()) } }
                    }
                    if (open) {
                        val close = {
                            pillFocus.requestFocus()
                            open = false
                        }
                        ChoicePanel("Order", listOf(ChoiceGroup(null, listOf(ChoiceRow("LastLive", "Last live", true), ChoiceRow("Name", "Name", false))) { close() }), close, Modifier.align(Alignment.TopEnd))
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** A screen reader is told which tab is the one in use, which only its colours show. */
    @Test
    fun theTabInUseSaysItIsSelected() {
        show(pill = null, selected = "Videos")
        compose.onNodeWithTag("tab-1").assertIsSelected().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        compose.onNodeWithTag("tab-0").assertIsNotSelected()
    }

    @Test
    fun noPillWithoutText() {
        show(pill = null)
        compose.onNodeWithTag("tab-2").assertTextEquals("Channels")
        compose.onNodeWithTag("choice-pill").assertDoesNotExist()
    }

    /** Up from the list lands on the tab in use, not on whichever is nearest, even from under the pill. */
    @Test
    fun upFromBelowLandsOnTheSelectedTab() {
        show(pill = "Most viewers")
        val pill = compose.onNodeWithTag("choice-pill").getUnclippedBoundsInRoot()
        val under = (0 until CARDS).first { index ->
            val card = compose.onNodeWithTag("card-$index").getUnclippedBoundsInRoot()
            (card.left + card.right) / 2 in pill.left..pill.right
        }
        assertTrue("a card under the pill, far from the selected tab", under > 0)
        compose.onNodeWithTag("card-$under").requestFocus()
        press(Key.DirectionUp)
        compose.onNodeWithTag("tab-0").assertIsFocused()

        compose.onNodeWithTag("card-2").requestFocus()
        press(Key.DirectionUp)
        compose.onNodeWithTag("tab-0").assertIsFocused()
    }

    /** Right from the last tab reaches the pill, which opens its panel; closed, the panel gives the focus back to the pill. */
    @Test
    fun thePillTakesFocusBack() {
        show(pill = "Last live", selected = "Channels")
        compose.onNodeWithTag("choice-pill").assertTextEquals("Last live")
        compose.onNodeWithTag("card-0").requestFocus()
        press(Key.DirectionUp)
        compose.onNodeWithTag("tab-2").assertIsFocused()
        press(Key.DirectionRight)
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        press(Key.Back)
        compose.onNodeWithTag("choice-LastLive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()

        // A pick that closes the panel gives it back the same way.
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("choice-Name").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        assertEquals("the tabs were not picked", null, picked)
    }

    /** Without the tab in the middle, the ones after it are still themselves: the one in use has the focus from below, and OK picks the one it says. */
    @Test
    fun aHiddenTabInTheMiddleKeepsTheOthers() {
        show(pill = null, selected = "Channels", tabs = listOf("Live", "Channels"))
        compose.onNodeWithTag("card-0").requestFocus()
        press(Key.DirectionUp)
        compose.onNodeWithTag("tab-1").assertTextEquals("Channels").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("Channels", picked)
        press(Key.DirectionLeft)
        press(Key.DirectionCenter)
        assertEquals("Live", picked)
    }

    /** The list under the tabs starts where the pill ends (it is taller than the tabs, centred on them), plus `grid-top`. */
    @Test
    fun listTopUnderTabsIsWhereThePillEndsPlusGridTop() {
        var top: Dp? = null
        var expected: Dp? = null
        compose.setContent {
            XtraTvTheme {
                val size = XtraTheme.size
                top = listTopUnderTabs()
                expected = XtraTheme.space.tabsTop + (size.tab + maxOf(size.tab, size.controlRegular)) / 2 + XtraTheme.space.gridTop
            }
        }
        compose.waitForIdle()
        assertEquals(expected!!.value, top!!.value, 0.001f)
    }

    private companion object {
        const val CARDS = 12
        const val CARD = 100
    }
}
