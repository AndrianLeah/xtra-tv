package io.github.andrianleah.xtratv.core.designsystem

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockup "Settings — Account, sign-out confirmation": a question, its consequence, Cancel first. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ConfirmDialogTest {
    @get:Rule val compose = createComposeRule()
    private val answers = mutableListOf<String>()

    private fun show() = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            ConfirmDialog(
                title = "Sign out Andrian?",
                message = "Their settings and resume points on this TV are deleted.",
                action = "Sign out",
                onConfirm = { answers += "yes" },
                onCancel = { answers += "no" },
            )
        }
    }

    @Test
    fun cancelHasTheFocus() {
        show()
        compose.onNodeWithText("Cancel").assertIsFocused()
    }

    /** It draws the one dialog card. */
    @Test
    fun itIsTheOneDialogCard() {
        show()
        compose.onNodeWithTag("dialog-card").assertWidthIsEqualTo(880.px)
    }

    @Test
    fun confirmAnswersYes() {
        show()
        compose.onNodeWithText("Sign out").performClick()
        assertEquals(listOf("yes"), answers)
    }

    /** Final review: the D-pad cannot leave the question for the screen behind it (a row there, out of sight). */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun theFocusStaysInTheDialog() {
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                Column {
                    PillButton("Behind", {})
                    ConfirmDialog("Sign out Andrian?", "Body", "Sign out", onConfirm = {}, onCancel = {})
                }
            }
        }
        compose.onNodeWithText("Cancel").assertIsFocused()

        compose.onNodeWithText("Cancel").performKeyInput {
            pressKey(Key.DirectionUp)
            pressKey(Key.DirectionLeft)
        }

        compose.onNodeWithText("Behind").assertIsNotFocused()
        compose.onNodeWithText("Cancel").assertIsFocused()
    }

    /** Android 16 sends no Back key: the system's Back closes it too, and not the screen under it. */
    @Test
    fun theSystemsBackClosesIt() {
        var back: OnBackPressedDispatcher? = null
        compose.setContent {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            XtraTvTheme { ConfirmDialog("Sign out Andrian?", "Body", "Sign out", onConfirm = { answers += "yes" }, onCancel = { answers += "no" }) }
        }
        compose.runOnIdle { checkNotNull(back).onBackPressed() }
        compose.waitForIdle()
        assertEquals(listOf("no"), answers)
    }
}
