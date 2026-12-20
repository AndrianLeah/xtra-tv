package io.github.andrianleah.xtratv.feature.signin

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onAllNodesWithTag
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockups "Who's watching?" 1 and 2. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class WhoScreenTest {
    @get:Rule val compose = createComposeRule()
    private val a = Person("a", "1", "andrian", "Andrian", null)
    private val b = Person("b", "2", "mia", "Mia", null)

    private fun show(people: List<Person>, focusId: String? = "a", canAdd: Boolean = true) = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme { WhoContent(people, focusId, canAdd, onChoose = {}, onAdd = {}) }
    }

    @Test
    fun peopleAndAddAreShown() {
        show(listOf(a, b))
        compose.onNodeWithText("Who’s watching?").assertIsDisplayed()
        compose.onNodeWithText("Andrian").assertIsDisplayed()
        compose.onNodeWithText("Mia").assertIsDisplayed()
        compose.onNodeWithText("Add").assertIsDisplayed()
    }

    /** The file's PersonTile: 360 x 440 with a picture of 260 in its box (the focused person's, the others are drawn at 220). */
    @Test
    fun tilesHaveTheDesignsSizes() {
        show(listOf(a, b))
        compose.waitForIdle()
        compose.onNodeWithTag("person-a").assertWidthIsEqualTo(360.px).assertHeightIsEqualTo(440.px)
        compose.onNodeWithTag("add").assertWidthIsEqualTo(360.px).assertHeightIsEqualTo(440.px)
        compose.onAllNodesWithTag("picture", useUnmergedTree = true)[0].assertWidthIsEqualTo(260.px)
    }

    @Test
    fun theSignInAgainMarkShows() {
        show(listOf(a, b.copy(needsSignIn = true)))
        compose.onNodeWithText("Sign in again").assertIsDisplayed()
    }

    @Test
    fun theFocusStartsOnTheLastWatcher() {
        show(listOf(a, b), focusId = "b")
        compose.onNodeWithTag("person-b").assertIsFocused()
    }

    @Test
    fun aFullTvHasNoAdd() {
        show(listOf(a, b), canAdd = false)
        compose.onNodeWithText("Add").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun italianCopy() {
        show(listOf(a, b.copy(needsSignIn = true)))
        compose.onNodeWithText("Chi guarda?").assertIsDisplayed()
        compose.onNodeWithText("Aggiungi").assertIsDisplayed()
        compose.onNodeWithText("Accedi di nuovo").assertIsDisplayed()
    }
}
