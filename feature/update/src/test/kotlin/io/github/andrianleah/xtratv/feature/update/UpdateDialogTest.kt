package io.github.andrianleah.xtratv.feature.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.update.Version
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class UpdateDialogTest {
    @get:Rule val compose = createComposeRule()

    private var container = Color.Unspecified

    private fun show(ui: UpdateUi) = compose.setContent {
        TvMode {
            XtraTvTheme {
                container = MaterialTheme.colorScheme.surfaceContainerLow
                UpdateDialogContent(ui, newer, Version(0, 3, 2), canOpenSettings = true, onUpdate = {}, onLater = {}, onRetry = {}, onOpenSettings = {})
            }
        }
    }

    /** The update is the one dialog: 880 wide, the corner cut at radius 48 (docs: xtra.size.dialog/width, extra-large-increased). */
    @Test
    fun updateDialogIsTheOneDialog() {
        show(UpdateUi.Offer(newer, Version(0, 3, 2)))
        compose.waitForIdle()
        compose.onNodeWithTag("dialog-card").assertWidthIsEqualTo(880.px)
                val image = compose.onNodeWithTag("dialog-card").captureToImage().toPixelMap()
        // (10,10) is outside both radii; (16,16) is inside a 48 corner (45 from its centre) and outside a 64 one (68).
        assertNotEquals(container, image[10, 10].compositeOver(Color.Black))
        assertEquals(container, image[16, 16].compositeOver(Color.Black))
    }

    /** Mockup "Update available". */
    @Test
    fun offerFocusesUpdate() {
        show(UpdateUi.Offer(newer, Version(0, 3, 2)))
        compose.waitForIdle()
        compose.onNodeWithText("Update available").assertExists()
        compose.onNodeWithText("Xtra TV 0.4.0 · you have 0.3.2").assertExists()
        compose.onNodeWithText("7TV zero-width emotes").assertExists()
        compose.onNodeWithText("Update").assertIsFocused()
    }

    /** Mockup "Update — downloading". */
    @Test
    fun downloadingShowsMegabytes() {
        show(UpdateUi.Downloading(9_856_614, 16_357_785))
        compose.onNodeWithText("Downloading · 9.4 of 15.6 MB").assertExists()
        compose.onNodeWithText("60%").assertExists()
    }

    /** OK pressed twice on Update must not cancel the download it has just started; Down then OK does. */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun aSecondPressOnUpdateDoesNotCancel() {
        var ui by mutableStateOf<UpdateUi>(UpdateUi.Offer(newer, Version(0, 3, 2)))
        var cancelled = 0
        compose.setContent { TvMode { XtraTvTheme { UpdateDialogContent(ui, newer, Version(0, 3, 2), true, { ui = UpdateUi.Downloading(0, 10) }, { cancelled++ }, {}, {}) } } }
        compose.waitForIdle()
        fun press(key: Key) {
            compose.onRoot().performKeyInput { pressKey(key) }
            compose.waitForIdle()
        }
        press(Key.DirectionCenter)
        compose.onNodeWithText("Cancel").assertExists()
        press(Key.DirectionCenter)
        assertEquals(0, cancelled)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        assertEquals(1, cancelled)
    }

    /** Mockup "Update — download failed". */
    @Test
    fun failedFocusesTryAgain() {
        show(UpdateUi.DownloadFailed(9_856_614, 16_357_785))
        compose.waitForIdle()
        compose.onNodeWithText("Couldn’t download the update").assertExists()
        compose.onNodeWithText("Stopped at 9.4 of 15.6 MB. Check the TV’s network connection.").assertExists()
        compose.onNodeWithText("Try again").assertIsFocused()
    }

    /** Android closes the app when "Install unknown apps" changes (seen on the Shield): the dialog says so up front. */
    @Test
    fun missingPermissionSaysAndroidClosesTheApp() {
        show(UpdateUi.NeedsPermission)
        compose.onNodeWithText("Allow Xtra TV to install updates").assertExists()
        compose.onNodeWithText(
            "On the TV: Settings → Device Preferences → Security & restrictions → Unknown sources → Xtra TV. " +
                "Android then closes Xtra TV: open it again and choose Update.",
        ).assertExists()
    }

    /** A note that wraps starts its second line under the text of its first, not under its bullet. */
    @Test
    fun aWrappedNoteLineStartsUnderTheTextNotTheBullet() {
        val note = "Chat beside the video now keeps its place when the stream restarts, and a followed channel that goes live while the list is open appears at once without leaving the screen"
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    UpdateDialogContent(
                        UpdateUi.Offer(newer, Version(0, 3, 2)), newer.copy(notes = listOf(note)), Version(0, 3, 2),
                        canOpenSettings = true, onUpdate = {}, onLater = {}, onRetry = {}, onOpenSettings = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        val node = compose.onNode(hasText("keeps its place", substring = true)).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        val _ = node.config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        val layout = layouts.single()
        assertTrue("the note wraps", layout.lineCount > 1)
        val textStart = layout.layoutInput.text.text.indexOf("Chat beside")
        val firstLineText = layout.getBoundingBox(textStart).left
        assertEquals(firstLineText, layout.getLineLeft(1), 0.5f)
        // And the text itself sits to the right of its bullet, with room between them.
        val bullet = compose.onNodeWithText("•").fetchSemanticsNode().boundsInRoot
        assertTrue("the text starts right of the bullet (${node.boundsInRoot.left} vs ${bullet.right})", node.boundsInRoot.left > bullet.right)
    }
}
