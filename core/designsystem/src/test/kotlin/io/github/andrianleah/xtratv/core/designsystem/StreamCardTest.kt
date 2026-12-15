package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StreamCardTest {
    @get:Rule val compose = createComposeRule()

    private val stream = LiveStream(
        userId = "1", login = "lunaplays", displayName = "LunaPlays", avatarUrl = null,
        title = "Cozy farm marathon", category = "Stardew Valley", viewers = 4200,
        startedAt = "2026-12-12T09:00:00Z", previewUrl = null, colorHex = "FF90B3",
    )

    @Test
    fun showsNameTitleAndCategory() {
        val focus = FocusRequester()
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            XtraTvTheme {
                StreamCard(stream, viewers = "4.2K", uptime = "1:12:03", onClick = {}, modifier = Modifier.testTag("card").focusRequester(focus))
            }
        }

        compose.onNodeWithText("LunaPlays").assertExists()
        compose.onNodeWithText("Cozy farm marathon").assertExists()
        compose.onNodeWithText("Stardew Valley").assertExists()
        // On a TV the D-pad puts Compose in keyboard mode, where clickable items take focus.
        compose.runOnIdle {
            inputMode.requestInputMode(InputMode.Keyboard)
            focus.requestFocus()
        }
        compose.onNodeWithTag("card").assertIsFocused()
    }

    /** On the TV the category was cut at the card's bottom (2026-12-15); real text sizes need the native graphics. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
    fun theCategoryIsWholeInsideTheCard() {
        compose.setContent { XtraTvTheme { StreamCard(stream, viewers = "4.2K", uptime = "1:12:03", onClick = {}, modifier = Modifier.testTag("card")) } }
        val card = compose.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val category = compose.onNodeWithText("Stardew Valley", useUnmergedTree = true)
        val height = category.fetchSemanticsNode().layoutInfo.height
        assertTrue("its line has the height it wants: $height", height >= 28)
        assertTrue(category.getUnclippedBoundsInRoot().bottom <= card.bottom)
    }
}
