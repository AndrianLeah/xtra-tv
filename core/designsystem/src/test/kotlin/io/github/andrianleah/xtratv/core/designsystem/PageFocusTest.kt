package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The focus of a page with tabs and a pill, as Browse, a category's and a channel's page hold it: the pill's panel, the
 * list under the tabs taking the focus or not, and Follow taking the focus back after its question.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PageFocusTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var choices: ChoicesFocus

    /** Each new value shows the list again, as a reload does. */
    private var shown by mutableIntStateOf(0)

    /**
     * The tabs and their pill, a list under them that takes the focus as the pages' lists do (here a failed one: its Try
     * again starts it over), and the panel the pill opens, whose picks reload the list behind it.
     */
    private fun show() {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                choices = rememberChoicesFocus()
                Box(Modifier.fillMaxSize()) {
                    Column {
                        TabsWithPill(listOf("Live", "Videos"), { it }, "Live", {}, "Most viewers", choices::openPanel, choices.pillFocus, choices.selectedTab)
                        key(shown) {
                            FocusedMessage(
                                "Can't reach Twitch", R.drawable.ic_info, XtraTheme.space.stateTabs,
                                action = "Try again", onAction = { choices.startOver { shown++ } }, takeFocus = choices.listTakesFocus,
                            )
                        }
                    }
                    if (choices.choosing) {
                        val order = ChoiceGroup(null, listOf(ChoiceRow("viewers", "Most viewers", true), ChoiceRow("recent", "Recent", false))) { shown++ }
                        ChoicePanel("Order", listOf(order), choices::closePanel, Modifier.align(Alignment.TopEnd))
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

    private fun openThePanel() {
        compose.onNodeWithTag("choice-pill").requestFocus()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("choice-viewers").assertIsFocused()
    }

    /** Open, the panel keeps the focus: the list stops taking it, so a pick that reloads it behind the panel leaves it there. */
    @Test
    fun openPanelKeepsTheFocusOffTheList() {
        show()
        compose.onNodeWithText("Try again").assertIsFocused()
        openThePanel()
        assertTrue(choices.choosing)
        assertFalse(choices.listTakesFocus)

        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals(1, shown)
        compose.onNodeWithTag("choice-recent").assertIsFocused()
    }

    /** Back closes the panel and the pill has the focus again; the list does not take it. */
    @Test
    fun closePanelFocusesThePill() {
        show()
        openThePanel()
        press(Key.Back)
        compose.onNodeWithTag("choice-viewers").assertDoesNotExist()
        assertFalse(choices.choosing)
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        assertFalse(choices.listTakesFocus)
    }

    /** A tab, Try again or a button in the list's place: the list takes the focus again, then the action runs and it shows. */
    @Test
    fun startOverLetsTheListTakeTheFocusThenRunsTheAction() {
        show()
        openThePanel()
        press(Key.Back)
        compose.onNodeWithTag("choice-pill").assertIsFocused()

        var takesFocus: Boolean? = null
        compose.runOnIdle { choices.startOver { takesFocus = choices.listTakesFocus; shown++ } }
        compose.waitForIdle()
        assertEquals(true, takesFocus)
        compose.onNodeWithText("Try again").assertIsFocused()
    }

    /** Whatever the answer, Follow has the focus after its question, not what had it before; nothing moves before one. */
    @Test
    fun afterTheQuestionFollowTakesTheFocus() {
        lateinit var question: FollowQuestion
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                question = rememberFollowQuestion()
                Box(Modifier.fillMaxSize()) {
                    Column {
                        PillButton("Following", { question.asking = true }, Modifier.focusRequester(question.followFocus).testTag("follow"))
                        PillButton("Watch live", {}, Modifier.testTag("watch"))
                    }
                    if (question.asking) UnfollowDialog("Luna", onConfirm = { question.asking = false }, onCancel = { question.asking = false })
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("follow").assertIsNotFocused()
        compose.onNodeWithTag("watch").requestFocus()
        compose.waitForIdle()

        compose.runOnIdle { question.asking = true }
        compose.waitForIdle()
        compose.onNodeWithText("Cancel").assertIsFocused()
        press(Key.DirectionCenter)
        assertFalse(question.asking)
        compose.onNodeWithTag("follow").assertIsFocused()

        compose.onNodeWithTag("watch").requestFocus()
        compose.runOnIdle { question.asking = true }
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow").requestFocus()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("follow").assertIsFocused()
    }

    /** The question stays open when the page is made again, as after a configuration change. */
    @Test
    fun theQuestionSurvivesARestore() {
        val restore = StateRestorationTester(compose)
        lateinit var question: FollowQuestion
        restore.setContent { XtraTvTheme { question = rememberFollowQuestion() } }
        compose.runOnIdle { question.asking = true }
        restore.emulateSavedInstanceStateRestore()
        compose.runOnIdle { assertTrue(question.asking) }
    }

    /**
     * The channel page's: a new [key] starts again whether the list takes the focus, from the value given with it; the
     * panel and the requesters stay as they were.
     */
    @Test
    fun aNewKeyStartsOnlyTheListsFocusAgain() {
        var key by mutableStateOf<String?>(null)
        var takes by mutableStateOf(false)
        compose.setContent { XtraTvTheme { choices = rememberChoicesFocus(listTakesFocus = takes, key = key) } }
        val first = choices
        assertFalse(first.listTakesFocus)
        compose.runOnIdle { first.choosing = true }

        takes = true
        compose.waitForIdle()
        assertFalse("the same key keeps the value", choices.listTakesFocus)

        key = "2"
        compose.waitForIdle()
        assertTrue(choices.listTakesFocus)
        assertTrue(choices.choosing)
        assertSame(first.pillFocus, choices.pillFocus)
        assertSame(first.selectedTab, choices.selectedTab)
    }
}
