package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    @Test
    fun confirmAnswersYes() {
        show()
        compose.onNodeWithText("Sign out").performClick()
        assertEquals(listOf("yes"), answers)
    }
}
