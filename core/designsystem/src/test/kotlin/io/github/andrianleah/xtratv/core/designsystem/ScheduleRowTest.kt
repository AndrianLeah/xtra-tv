package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.width
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Mockup "Channel — Schedule, the next streams, the first focused": a channel's coming streams, one row each, in a group. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // Texts as wide as on a TV.
class ScheduleRowTest {
    @get:Rule val compose = createComposeRule()
    private val focus = FocusRequester()
    private var clicks = 0

    /** Three rows as the page puts them: at the page margin, across the page, `group` apart. */
    private fun show() = compose.setContent {
        TvMode {
            XtraTvTheme {
                Column(Modifier.fillMaxWidth().padding(horizontal = XtraTheme.space.page), verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) {
                    ScheduleRow(
                        "Today · 09:30 – 13:30", "LCK", "League of Legends", null, nowLabel = "Now", cancelled = null, colorHex = BRAND,
                        onClick = { clicks++ }, modifier = Modifier.testTag("now").focusRequester(focus), last = false,
                    )
                    ScheduleRow(
                        "Sat 20 Dec · 17:00 – 23:00", "LEC", "League of Legends", null, nowLabel = null, cancelled = "Cancelled", colorHex = BRAND,
                        onClick = {}, modifier = Modifier.testTag("cancelled"), first = false, last = false,
                    )
                    ScheduleRow(
                        "Mon 22 Dec · 19:00 – 23:00", "Christmas Q&A", null, null, nowLabel = null, cancelled = null, colorHex = BRAND,
                        onClick = {}, modifier = Modifier.testTag("plain"), first = false,
                    )
                }
            }
        }
    }

    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /** How [text] is laid out and drawn. */
    private fun layout(text: String): TextLayoutResult =
        compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.let {
            val out = mutableListOf<TextLayoutResult>()
            val _ = it(out)
            out.single()
        }

    private fun colorOf(text: String): Color = layout(text).layoutInput.style.color

    /** The segment under way has the LIVE badge reading "Now", a cancelled one "Cancelled" in the meta colour; both follow the title. */
    @Test
    fun scheduleRowShowsNowAndCancelled() {
        show()
        compose.onAllNodesWithTag("live-badge", useUnmergedTree = true).assertCountEquals(1)
        compose.onNode(hasText("Now") and hasAnyAncestor(hasTestTag("now")), useUnmergedTree = true).assertHeightIsEqualTo(38.px)
        assertEquals("Now follows the title", 16.px.value, (bounds("Now").left - bounds("LCK").right).value, 0.5f)
        assertEquals("Cancelled follows the title", 16.px.value, (bounds("Cancelled").left - bounds("LEC").right).value, 0.5f)
        assertEquals(XtraTheme.colors.onSurfaceMeta, colorOf("Cancelled"))

        // The category with its box art at the row's end, `row-x` from it; a segment without one has neither.
        compose.onAllNodesWithText("League of Legends", useUnmergedTree = true).assertCountEquals(2)
        compose.onAllNodesWithTag("schedule-box-art", useUnmergedTree = true).assertCountEquals(2)
        val art = compose.onAllNodesWithTag("schedule-box-art", useUnmergedTree = true)[0].assertWidthIsEqualTo(48.px).assertHeightIsEqualTo(64.px)
        val row = compose.onNodeWithTag("now").getUnclippedBoundsInRoot()
        val category = compose.onAllNodesWithText("League of Legends", useUnmergedTree = true)[0].getUnclippedBoundsInRoot()
        assertEquals("the category ends `row-x` in", 36.px.value, (row.right - category.right).value, 0.5f)
        assertEquals("the box art before it", 16.px.value, (category.left - art.getUnclippedBoundsInRoot().right).value, 0.5f)
        compose.onNodeWithTag("now").assertHeightIsEqualTo(88.px)
    }

    /** The title starts where the grid's second column does: the page margin, a card and `grid-column`; the time `row-x` in. */
    @Test
    fun scheduleRowLinesUpWithTheSecondColumn() {
        show()
        val second = XtraTheme.space.page + XtraTheme.size.cardWidth + XtraTheme.space.gridColumn
        listOf("LCK", "LEC", "Christmas Q&A").forEach { assertEquals(it, second.value, bounds(it).left.value, 0.5f) }
        assertEquals("the time", (XtraTheme.space.page + XtraTheme.space.rowX).value, bounds("Today · 09:30 – 13:30").left.value, 0.5f)
    }

    /**
     * A time longer than its column (American English, 12 hours) shows whole on one line, and pushes the title on,
     * `icon-label` after it; a short one keeps the title where the grid's second column starts.
     */
    @Test
    fun aLongTimeIsNeverCut() {
        val long = "Fri, Dec 19 · 10:00 AM – 12:30 PM"
        val short = "Today · 09:30 – 13:30"
        compose.setContent {
            XtraTvTheme {
                Column(Modifier.fillMaxWidth().padding(horizontal = XtraTheme.space.page), verticalArrangement = Arrangement.spacedBy(XtraTheme.space.group)) {
                    ScheduleRow(long, "Morning show", "Just Chatting", null, nowLabel = null, cancelled = null, colorHex = BRAND, onClick = {}, last = false)
                    ScheduleRow(short, "LCK", "League of Legends", null, nowLabel = null, cancelled = null, colorHex = BRAND, onClick = {}, first = false)
                }
            }
        }
        val time = layout(long)
        assertEquals("one line", 1, time.lineCount)
        val whole = with(compose.density) { time.multiParagraph.intrinsics.maxIntrinsicWidth.toDp() }
        assertTrue("as wide as the whole time: ${bounds(long).width} of $whole", bounds(long).width.value >= whole.value - 0.5f)
        assertFalse("no ellipsis", time.isLineEllipsized(0))
        assertEquals("the title after the time", XtraTheme.space.iconLabel.value, (bounds("Morning show").left - bounds(long).right).value, 0.5f)
        val second = XtraTheme.space.page + XtraTheme.size.cardWidth + XtraTheme.space.gridColumn
        assertTrue("the long time is wider than its column", bounds("Morning show").left > second)
        assertEquals("a short time keeps the column", second.value, bounds("LCK").left.value, 0.5f)
    }

    /** The focused row takes the channel's focus tones, as its tile does: the time and the title in the focus text. OK presses it. */
    @Test
    fun aFocusedRowTakesTheChannelsTones() {
        show()
        assertEquals(XtraColorScheme.onSurface, colorOf("LCK"))
        compose.runOnIdle { focus.requestFocus() }
        compose.waitForIdle()
        compose.onNodeWithTag("now").assertIsFocused()
        val tones = XtraTheme.focus(brandColor(BRAND))
        assertEquals(tones.text, colorOf("LCK"))
        assertEquals(tones.text, colorOf("Today · 09:30 – 13:30"))
        compose.press(Key.DirectionCenter)
        assertEquals(1, clicks)
    }

    private companion object {
        const val BRAND = "FF90B3"
    }
}
