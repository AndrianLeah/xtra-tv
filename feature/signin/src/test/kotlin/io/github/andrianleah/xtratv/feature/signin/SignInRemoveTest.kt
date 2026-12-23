package io.github.andrianleah.xtratv.feature.signin

import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Mockup 6: Sign in for a person who must sign in again offers "Remove from this TV"; Sign in otherwise does not. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class SignInRemoveTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun removeShowsForAPersonToSignInAgain() {
        compose.setContent { XtraTvTheme { SignInContent(SignInState.Requesting, onNewCode = {}, onRemove = {}) } }
        compose.onNodeWithText("Remove from this TV").assertIsDisplayed()
    }

    @Test
    fun otherwiseThereIsNoRemove() {
        compose.setContent { XtraTvTheme { SignInContent(SignInState.Requesting, onNewCode = {}, onRemove = null) } }
        compose.onNodeWithText("Remove from this TV").assertDoesNotExist()
    }

    /** Mockup "Sign in — the code in boxes": a 460 panel for the QR, a 110 x 150 box for a letter, the code boxes 118 apart. */
    @Test
    fun theQrPanelAndTheCodeBoxesHaveTheDesignsSizes() {
        compose.setContent { XtraTvTheme { SignInContent(SignInState.Requesting, onNewCode = {}, onRemove = null) } }
        compose.onNodeWithTag("qr-panel").assertWidthIsEqualTo(460.px).assertHeightIsEqualTo(460.px)
        compose.onNodeWithTag("code").assertHeightIsEqualTo(150.px).assertWidthIsEqualTo((8 * 110 + 6 * 8 + 40).px)
    }

    @Test
    fun aRefusedSignInOffersANewCode() {
        compose.setContent { XtraTvTheme { SignInContent(SignInState.Failed(SignInProblem.Refused), onNewCode = {}) } }
        compose.onNodeWithText("Twitch didn’t confirm the sign-in").assertIsDisplayed()
        compose.onNodeWithText("New code").assertIsDisplayed()
    }

    @Test
    fun aFullTvSaysSo() {
        compose.setContent { XtraTvTheme { SignInContent(SignInState.Failed(SignInProblem.Full), onNewCode = {}) } }
        compose.onNodeWithText("No room for another person").assertIsDisplayed()
        compose.onNodeWithText("This TV already has 5 people. Remove one, then try again.").assertIsDisplayed()
    }
}
