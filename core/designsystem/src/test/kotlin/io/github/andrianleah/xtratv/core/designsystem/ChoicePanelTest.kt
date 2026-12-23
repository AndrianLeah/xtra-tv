package io.github.andrianleah.xtratv.core.designsystem

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.andrianleah.xtratv.core.model.VideoOrder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockup "Following — Order panel, Last live chosen", with Browse's groups: groups of rows in a side panel. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChoicePanelTest {
    @get:Rule val compose = createComposeRule()
    private val picks = mutableListOf<String>()
    private var closes = 0

    private val order = ChoiceGroup(
        "Order",
        listOf(ChoiceRow("MostViewers", "Most viewers", false), ChoiceRow("RecentlyStarted", "Recently started", true), ChoiceRow("Recommended", "Recommended", false)),
    ) { picks += "order $it" }

    private fun languages(vararg chosen: String) = ChoiceGroup(
        "Language",
        listOf("All" to "All languages", "EN" to "English", "IT" to "Italiano", "PL" to "Polski").map { (key, label) -> ChoiceRow(key, label, key in chosen) },
    ) { picks += "language $it" }

    /** The panel at the right edge, with something focusable under it that the arrows must never reach. */
    private fun show(vararg groups: ChoiceGroup) {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.align(Alignment.BottomStart).size(40.px).testTag("below").focusable())
                    ChoicePanel("Order and language", groups.toList(), onClose = { closes++ }, Modifier.align(Alignment.TopEnd))
                }
            }
        }
        compose.waitForIdle()
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun focusStartsOnTheChosenRow() {
        show(order, languages("IT"))
        compose.onNodeWithText("Order and language").assertIsDisplayed()
        compose.onNodeWithText("Order").assertIsDisplayed()
        compose.onNodeWithText("Language").assertIsDisplayed()
        compose.onNodeWithTag("choice-RecentlyStarted").assertTextEquals("Recently started").assertIsFocused().assertIsSelected()
        compose.onNodeWithTag("choice-MostViewers").assertIsNotSelected()
        compose.onNodeWithTag("choice-IT").assertIsSelected().assertIsNotFocused()
        compose.onNodeWithTag("choice-All").assertIsNotSelected()
    }

    /** Each group answers its own picks, and the panel stays open with the focus where it was: the caller closes it. */
    @Test
    fun aPickCallsTheGroupAndStaysOpen() {
        show(order, languages())
        press(Key.DirectionDown)
        compose.onNodeWithTag("choice-Recommended").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("order Recommended"), picks)
        compose.onNodeWithTag("choice-Recommended").assertIsFocused()

        // Down from a group's last row passes its label to the next group's first row.
        press(Key.DirectionDown)
        compose.onNodeWithTag("choice-All").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals(listOf("order Recommended", "language EN"), picks)
        compose.onNodeWithTag("choice-EN").assertIsFocused()
        assertEquals("a pick does not close the panel", 0, closes)
    }

    /** The languages are several choices at once: every chosen row has the check. */
    @Test
    fun severalRowsCanBeChosen() {
        show(order, languages("EN", "IT"))
        compose.onNodeWithTag("choice-EN").assertIsSelected()
        compose.onNodeWithTag("choice-IT").assertIsSelected()
        compose.onNodeWithTag("choice-All").assertIsNotSelected()
        compose.onNodeWithTag("choice-PL").assertIsNotSelected()
    }

    @Test
    fun backCloses() {
        show(order, languages())
        press(Key.Back)
        assertEquals(1, closes)
        press(Key.Escape)
        assertEquals(2, closes)
        assertEquals("closing picks nothing", emptyList<String>(), picks)
    }

    /** Browse's Language group has 36 rows, taller than the screen: the list scrolls to the row with the focus, and stays in the panel. */
    @Test
    fun aLongGroupScrollsToItsLastRow() {
        show(ChoiceGroup("Language", (0 until 36).map { ChoiceRow("l$it", "Language $it", it == 0) }) { picks += it })
        compose.onNodeWithTag("choice-l0").assertIsFocused()
        repeat(35) { press(Key.DirectionDown) }
        compose.onNodeWithTag("choice-l35").assertIsFocused().assertIsDisplayed()
        compose.onNodeWithText("Order and language").assertIsDisplayed()

        press(Key.DirectionDown)
        compose.onNodeWithTag("choice-l35").assertIsFocused()
        compose.onNodeWithTag("below").assertIsNotFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("l35"), picks)
    }

    /** A chosen row past the panel's first screen is brought into view to take the focus. */
    @Test
    fun aChosenRowFarDownComesIntoView() {
        show(ChoiceGroup("Language", (0 until 36).map { ChoiceRow("l$it", "Language $it", it == 30) }) { picks += it })
        compose.onNodeWithTag("choice-l30").assertIsFocused().assertIsDisplayed()
    }

    /** A category's and a channel's panels: a group of an enum's values, each row keyed by the prefix and the value's name. */
    @Test
    fun enumChoiceGroupKeysAndPicks() {
        val picked = mutableListOf<VideoOrder>()
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                val order = enumChoiceGroup(R.string.designsystem_order, "order-", VideoOrder.entries, VideoOrder.MostViewed, { it.label }) { picked += it }
                ChoicePanel("Videos", listOf(order), onClose = { closes++ })
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Order").assertIsDisplayed()
        compose.onNodeWithTag("choice-order-Newest").assertTextEquals("Newest first").assertIsNotSelected()
        compose.onNodeWithTag("choice-order-MostViewed").assertTextEquals("Most viewed").assertIsSelected().assertIsFocused()
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        assertEquals(listOf(VideoOrder.Newest), picked)
        assertEquals("a pick does not close the panel", 0, closes)
    }

    /** Android 16 sends no Back key: the system's Back closes it too, and not the screen under it. */
    @Test
    fun theSystemsBackClosesIt() {
        var back: OnBackPressedDispatcher? = null
        compose.setContent {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            XtraTvTheme { ChoicePanel("Order", listOf(order), onClose = { closes++ }) }
        }
        compose.runOnIdle { checkNotNull(back).onBackPressed() }
        compose.waitForIdle()
        assertEquals(1, closes)
    }
}
