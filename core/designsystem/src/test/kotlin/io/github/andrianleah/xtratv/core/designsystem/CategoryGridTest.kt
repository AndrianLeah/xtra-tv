package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Browse's categories keep loading as the streams do, a row of box art at a time. */
@RunWith(RobolectricTestRunner::class)
class CategoryGridTest {
    @get:Rule val compose = createComposeRule()
    private var asks = 0
    private var retries = 0

    /** c1 … c16: two rows of eight; c9 starts the last row. */
    private val categories = (1..16).map { Category("c$it", "C$it", null, 1_000) }

    private fun show(more: More = More.Idle, takeFocus: Boolean = true) = compose.setContent {
        TvMode {
            XtraTvTheme {
                CategoryGrid(
                    categories, null, {}, top = 0.px, takeFocus = takeFocus,
                    more = more, onMore = { asks++ }, moreFailed = "Couldn't load more categories", onRetryMore = { retries++ },
                )
            }
        }
    }

    @Test
    fun focusOnTheLastRowAsksForMore() {
        show()
        compose.press(Key.DirectionRight, times = 2)
        compose.onNodeWithTag("category-c3").assertIsFocused()
        assertEquals(0, asks)
        compose.press(Key.DirectionLeft, times = 2)
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("category-c9").assertIsFocused()
        assertEquals(1, asks)
    }

    @Test
    fun loadingShowsPlaceholders() {
        show(More.Loading)
        compose.onAllNodesWithTag("more-placeholder").assertCountEquals(8)
        (0 until 8).forEach { compose.onAllNodesWithTag("more-placeholder")[it].assert(notFocusable) }
        compose.press(Key.DirectionDown, times = 2)
        compose.onNodeWithTag("category-c9").assertIsFocused()
    }

    @Test
    fun aFailureOffersTryAgain() {
        show(More.Failed)
        compose.onNodeWithText("Couldn't load more categories").assertExists()
        compose.assertFailedRowUnder("category-c9")
        compose.press(Key.DirectionDown, times = 2)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(1, retries)
        assertEquals(0, asks)
    }

    /**
     * A card with the focus leaves the list (a category unfollowed on its page): the focus goes to the card now in its
     * place, or to the last card when the list got shorter than that.
     */
    @Test
    fun aRemovedFocusedCardHandsTheFocusOn() {
        val shown = mutableStateOf(listOf("a", "b", "c").map { Category(it, it, null, 1_000) })
        compose.setContent { TvMode { XtraTvTheme { CategoryGrid(shown.value, null, {}, top = 0.px) } } }
        compose.waitForIdle()
        compose.press(Key.DirectionRight)
        compose.onNodeWithTag("category-b").assertIsFocused()

        compose.runOnIdle { shown.value = shown.value.filter { it.name != "b" } }
        compose.waitForIdle()
        compose.onNodeWithTag("category-b").assertDoesNotExist()
        compose.onNodeWithTag("category-c").assertIsFocused()

        compose.runOnIdle { shown.value = shown.value.filter { it.name != "c" } }
        compose.waitForIdle()
        compose.onNodeWithTag("category-a").assertIsFocused()
    }

    @Test
    fun noFocusWhenNotTaking() {
        show(takeFocus = false)
        compose.onAllNodes(isFocused()).assertCountEquals(0)
    }

    /** Before the first page: two rows of box-art placeholders where the cards go, from [top], that never take the focus. */
    @Test
    fun skeletonStandsWhereTheCardsGo() {
        compose.setContent { TvMode { XtraTvTheme { CategoryGridSkeleton(top = 40.px) } } }
        val placeholders = compose.onAllNodesWithTag("grid-placeholder")
        placeholders.assertCountEquals(16)
        (0 until 16).forEach { placeholders[it].assert(notFocusable) }
        val first = placeholders[0].getUnclippedBoundsInRoot()
        assertEquals("the page margin", 116.px.value, first.left.value, 0.5f)
        assertEquals("the first row at top", 40.px.value, first.top.value, 0.5f)
        assertEquals("box art", 180.px.value, (first.right - first.left).value, 0.5f)
        assertEquals("eight a row", first.top.value, placeholders[7].getUnclippedBoundsInRoot().top.value, 0.5f)
        assertEquals("the ninth starts the next row", first.left.value, placeholders[8].getUnclippedBoundsInRoot().left.value, 0.5f)
    }
}
