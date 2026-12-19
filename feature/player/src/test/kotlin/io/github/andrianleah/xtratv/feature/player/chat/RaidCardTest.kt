package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.watch.Raid
import io.github.andrianleah.xtratv.core.watch.RaidState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Mockups "Raid — the countdown in the chat column, Stay here focused" and "Raid — going now". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class RaidCardTest {
    @get:Rule val compose = createComposeRule()

    private val raid = Raid("r1", "9", "driftwave", "driftwave", null, "Forza Horizon 5", 1_100, createdAtSec = 1_000, forceSeconds = 90, jitterSeconds = 0)
    private var stays = 0

    /** 42 s before the raid goes, in the chat column's 416 px. */
    private fun show(going: Boolean = false, raid: Raid = this.raid) {
        compose.setContent {
            XtraTvTheme {
                Box(Modifier.width(416.px)) { RaidCard(RaidState(raid, going), nowMs = 1_048_000, focused = true, onStay = { stays++ }) }
            }
        }
        compose.waitForIdle()
    }

    private fun seen(text: String) = compose.onNodeWithText(text).assertExists()

    @Test
    fun showsWhereTheRaidGoesAndTheTimeLeft() {
        show()
        listOf("Raid · 0:42 left", "driftwave", "Forza Horizon 5 · 1.1K viewers", "Stay here").forEach(::seen)
    }

    @Test
    fun goingNowReplacesTheTime() {
        show(going = true)
        seen("Raid · going now")
        compose.onNodeWithText("Raid · 0:42 left").assertDoesNotExist()
    }

    @Test
    fun stayHereCallsBack() {
        show()
        compose.onNodeWithTag("raid-stay").performClick()
        assertEquals(1, stays)
    }

    /** The design file's card: 24 around, the head (26), 16, the picture (88), 24, Stay here (80) across the card. Real text metrics. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theCardIsTheMockups() {
        show()
        val card = compose.onNodeWithTag("raid-card").fetchSemanticsNode().boundsInRoot
        val picture = compose.onNodeWithTag("raid-picture", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val stay = compose.onNodeWithTag("raid-stay").fetchSemanticsNode().boundsInRoot
        assertEquals(282f, card.height, 1f)
        assertEquals(88f, picture.height, 1f)
        assertEquals(24f + 26f + 16f, picture.top - card.top, 1f)
        assertEquals(24f, picture.left - card.left, 1f)
        assertEquals(24f, stay.top - picture.bottom, 1f)
        assertEquals(80f, stay.height, 1f)
        assertEquals(416f - 48f, stay.width, 1f)
        val label = compose.onNodeWithText("Stay here", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals("the label in the middle", stay.center.x, label.center.x, 1f)
    }

    /** A long meta takes a second line beside the picture instead of losing the count: the name and two lines fill its 88, so the card stays 282. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aLongMetaTakesTwoLinesAndTheCardKeepsItsHeight() {
        val meta = "Grand Theft Auto V · 12.3K viewers"
        show(raid = raid.copy(targetCategory = "Grand Theft Auto V", targetViewers = 12_345))
        val out = mutableListOf<TextLayoutResult>()
        val _ = compose.onNodeWithText(meta).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(out)
        val laid = out.single()
        assertEquals("on two lines", 2, laid.lineCount)
        assertEquals("shown whole", meta.length, laid.getLineEnd(1, visibleEnd = true))
        assertFalse("not cut", laid.hasVisualOverflow)
        assertEquals(282f, compose.onNodeWithTag("raid-card").fetchSemanticsNode().boundsInRoot.height, 1f)
        val picture = compose.onNodeWithTag("raid-picture", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val lines = compose.onNodeWithText(meta, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val name = compose.onNodeWithText("driftwave", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("within the picture's height: $name, $lines, $picture", name.top >= picture.top - 1f && lines.bottom <= picture.bottom + 1f)
    }
}
