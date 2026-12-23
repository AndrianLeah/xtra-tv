package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.model.LiveStream
import org.junit.Assert.assertEquals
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
                StreamCard(stream, viewers = "4.2K", uptime = { "1:12:03" }, onClick = {}, modifier = Modifier.testTag("card").focusRequester(focus))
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
        compose.setContent { XtraTvTheme { StreamCard(stream, viewers = "4.2K", uptime = { "1:12:03" }, onClick = {}, modifier = Modifier.testTag("card")) } }
        val card = compose.onNodeWithTag("card").getUnclippedBoundsInRoot()
        val category = compose.onNodeWithText("Stardew Valley", useUnmergedTree = true)
        val height = category.fetchSemanticsNode().layoutInfo.height
        assertTrue("its line has the height it wants: $height", height >= 26)
        assertTrue(category.getUnclippedBoundsInRoot().bottom <= card.bottom)
    }

    /** The card is 398 × 344 px: room for a Japanese title (and the lines of the roles, 32 + 26 + 26 under a 224 preview). */
    @Test
    @Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
    fun theCardIs398By344() {
        compose.setContent { XtraTvTheme { StreamCard(stream, viewers = "4.2K", uptime = { "1:12:03" }, onClick = {}, modifier = Modifier.testTag("card")) } }
        compose.onNodeWithTag("card").assertWidthIsEqualTo(398.px).assertHeightIsEqualTo(344.px)
    }

    /**
     * The category stays whole inside the 344 px card: with a Japanese title, and with the worst title the card allows.
     * The test font draws a glyph about a pixel wide, so the brief's title never wraps by itself: the second title is
     * long enough to fill every line the card lets the title have. If the card gets shorter, or the title more lines,
     * the category's bottom passes the card's.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
    fun japaneseTitleKeepsTheCategoryWhole() {
        val japanese = "配信者と一緒に遊ぼう！今日は新しいダンジョンに挑戦します"
        var title by mutableStateOf(japanese)
        compose.setContent {
            XtraTvTheme { StreamCard(stream.copy(title = title, category = "原神", displayName = "配信者"), viewers = "4.2K", uptime = { "1:12:03" }, onClick = {}, modifier = Modifier.testTag("card")) }
        }
        for (shown in listOf(japanese, japanese.repeat(40))) {
            title = shown
            compose.waitForIdle()
            val card = compose.onNodeWithTag("card").getUnclippedBoundsInRoot()
            val category = compose.onNodeWithText("原神", useUnmergedTree = true)
            val line = category.fetchSemanticsNode().layoutInfo.height
            assertTrue("the category's line is not cut: $line px", line >= 26)
            val bottom = category.getUnclippedBoundsInRoot().bottom
            assertTrue("the category ends at $bottom, inside the card's ${card.bottom} (${shown.length} characters)", bottom <= 344.px && bottom <= card.bottom)
        }
    }

    /** A Japanese title or category is taller than its line height: every line of the card is laid out whole inside it. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aJapaneseStreamKeepsEveryLineWhole() {
        val japanese = stream.copy(displayName = "ルナ", title = "日本語のタイトル：ルナの農場マラソン配信", category = "スターデューバレー")
        compose.setContent { XtraTvTheme { StreamCard(japanese, viewers = "4.2K", uptime = { "1:12:03" }, onClick = {}, modifier = Modifier.testTag("card")) } }
        compose.assertTextLinesAreWhole(compose.onNodeWithTag("card"), "ルナ", japanese.title, japanese.category!!)
    }

    /** Each time the card's own body composes again: its root's modifier is made again with it. */
    private fun Modifier.countingCompositions(count: () -> Unit) = composed { count(); this }

    /** The clock ticks every second for every card on the page: only its chip changes. */
    @Test
    fun aSecondThatPassesComposesOnlyTheChip() {
        var uptime by mutableStateOf("1:12:03")
        var composed = 0
        val modifier = Modifier.countingCompositions { composed++ }
        compose.setContent { XtraTvTheme { StreamCard(stream, viewers = "4.2K", uptime = { uptime }, onClick = {}, modifier = modifier) } }
        compose.waitForIdle()
        val before = composed

        uptime = "1:12:04"
        compose.waitForIdle()

        compose.onNodeWithText("1:12:04", useUnmergedTree = true).assertExists()
        assertEquals(before, composed)
    }

    /** The focus grows over many frames: they are drawn, not composed. */
    @Test
    fun theFocusGrowsWithoutComposingTheCard() {
        val focus = FocusRequester()
        lateinit var inputMode: InputModeManager
        var composed = 0
        val modifier = Modifier.countingCompositions { composed++ }.focusRequester(focus)
        compose.setContent {
            inputMode = LocalInputModeManager.current
            XtraTvTheme { StreamCard(stream, viewers = "4.2K", uptime = { "1:12:03" }, onClick = {}, modifier = modifier) }
        }
        compose.waitForIdle()
        val before = composed

        compose.runOnIdle {
            inputMode.requestInputMode(InputMode.Keyboard)
            focus.requestFocus()
        }
        compose.waitForIdle()

        assertTrue("composed ${composed - before} times", composed - before in 1..2)
    }
}
