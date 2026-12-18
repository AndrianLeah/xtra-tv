package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import io.github.andrianleah.xtratv.core.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Each card's Show all is that card with a chevron in its picture's place: the same size, and the same focus look as the
 * card has in the app's own tones (a channel tile's container, a box art's ring, a video card's container).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ShowAllTest {
    @get:Rule val compose = createComposeRule()

    private val card = FocusRequester()
    private val all = FocusRequester()

    /** The [cardContent] and its Show all in a row, tagged "card" and "all". */
    private fun show(cardContent: @Composable (Modifier) -> Unit, allContent: @Composable (Modifier) -> Unit) {
        lateinit var inputMode: InputModeManager
        compose.setContent {
            inputMode = LocalInputModeManager.current
            XtraTvTheme {
                // Far apart: a focused card's container and glow reach past its edges.
                Row(horizontalArrangement = Arrangement.spacedBy(400.px)) {
                    cardContent(Modifier.testTag("card").focusRequester(card))
                    allContent(Modifier.testTag("all").focusRequester(all))
                }
            }
        }
        compose.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
    }

    private fun size(tag: String): IntSize = compose.onNodeWithTag(tag).fetchSemanticsNode().size

    /** The colour at ([x], [y]) of [tag] once [focus] has the focus and its animations have settled. */
    private fun focusedPixel(tag: String, focus: FocusRequester, x: Int, y: Int): Color {
        compose.runOnIdle { focus.requestFocus() }
        compose.waitForIdle()
        return compose.onNodeWithTag(tag).captureToImage().toPixelMap()[x, y]
    }

    private fun restPixel(tag: String, x: Int, y: Int): Color = compose.onNodeWithTag(tag).captureToImage().toPixelMap()[x, y]

    @Test
    fun aChannelTilesShowAllIsTheTileWithItsFocusedContainer() {
        show(
            { ChannelTile("LunaPlays", null, null, "lunaplays", "Offline", live = false, onClick = {}, modifier = it) },
            { ChannelTileShowAll("Show all", "Channels", "all-Channels", onClick = {}, modifier = it) },
        )
        assertEquals(size("card"), size("all"))
        // Above the picture, inside the tile: the focused tile's container, the same for both.
        val x = size("card").width / 2
        val atRest = restPixel("all", x, 4)
        val focusedCard = focusedPixel("card", card, x, 4)
        val focusedAll = focusedPixel("all", all, x, 4)
        assertEquals(AccentTones.container.toArgb(), focusedAll.toArgb())
        assertEquals(focusedCard, focusedAll)
        assertNotEquals(atRest, focusedAll)
    }

    @Test
    fun aCategoryCardsShowAllIsTheCardWithItsFocusRing() {
        show(
            { CategoryCard(Category("Chess", "Chess", null, 10), onClick = {}, modifier = it) },
            { CategoryCardShowAll("Show all", "Categories", onClick = {}, modifier = it) },
        )
        assertEquals(size("card"), size("all"))
        // The box art's left edge, halfway down: the ring once focused.
        val y = 120
        val atRest = restPixel("all", 1, y)
        val focusedCard = focusedPixel("card", card, 1, y)
        val focusedAll = focusedPixel("all", all, 1, y)
        assertEquals(focusedCard, focusedAll)
        assertNotEquals(atRest, focusedAll)
    }

    @Test
    fun aVideoCardsShowAllIsTheCardWithItsFocusedContainer() {
        show(
            { VideoCard("A title", "lunaplays", null, "1:02:03", null, null, null, {}, it) },
            { VideoCardShowAll("Show all", "Videos", onClick = {}, modifier = it) },
        )
        assertEquals(size("card"), size("all"))
        // Between the preview (224 high) and the title: the focused card's container behind the text.
        val y = 230
        val atRest = restPixel("all", 2, y)
        val focusedCard = focusedPixel("card", card, 2, y)
        val focusedAll = focusedPixel("all", all, 2, y)
        assertEquals(AccentTones.container.toArgb(), focusedAll.toArgb())
        assertEquals(focusedCard, focusedAll)
        assertNotEquals(atRest, focusedAll)
    }
}
