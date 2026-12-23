package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.testing.KeyInput
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollChoice
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionOutcome
import io.github.andrianleah.xtratv.core.watch.PredictionStatus
import io.github.andrianleah.xtratv.feature.player.PointsClaimed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Mockups "Player — bonus claimed chip", "… poll in the chat", "… prediction in the chat" and the collapsed ones. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
class LiveCardsTest {
    @get:Rule val compose = createComposeRule()

    private val calls = mutableListOf<String>()
    private val poll = Poll(
        "p1", "42", "Which greenhouse next?", listOf(PollChoice("a", "Glass dome", 796), PollChoice("b", "Wooden barn", 347), PollChoice("c", "Underground", 141)),
        PollStatus.Active, endsAtMs = 42_000,
    )
    private val prediction = Prediction(
        "e1", "42", "Will Luna finish today?",
        listOf(PredictionOutcome("y", "Yes", 412_000, 318, "BLUE"), PredictionOutcome("n", "No", 168_000, 1, "PINK")),
        PredictionStatus.Active, locksAtMs = 72_000, winningOutcomeId = null,
    )

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            KeyInput()
            XtraTvTheme { content() }
        }
        compose.waitForIdle()
    }

    private fun showPoll(poll: Poll = this.poll, collapsed: Boolean = false, buttons: Boolean = false) = show {
        PollCard(poll, nowMs = 0, Modifier, collapsed, buttons, onCollapse = { calls += "collapse" }, onClose = { calls += "close" })
    }

    private fun showPrediction(prediction: Prediction = this.prediction, collapsed: Boolean = false) = show {
        PredictionCard(prediction, nowMs = 0, Modifier, collapsed, buttons = false, onCollapse = {}, onClose = {})
    }

    private fun showPoints(points: Long) = showPrediction(prediction.copy(outcomes = listOf(PredictionOutcome("y", "Yes", points, 318, "BLUE"))))

    private fun seen(text: String) = compose.onNodeWithText(text).assertExists()
    private fun notSeen(text: String) = compose.onNodeWithText(text).assertDoesNotExist()

    @Test
    fun anActivePollShowsItsChoicesAndTimeLeft() {
        showPoll()
        listOf("Poll ·", "0:42 left", "Which greenhouse next?", "Glass dome", "62%", "Wooden barn", "27%", "Underground", "11%", "1,284 votes").forEach(::seen)
    }

    /** In the normal chat: the leader's share is light and the rest of its row dark, so [text] is dark on the one, light on the other. */
    private fun readableOnBothSides(votes: Long, text: String) {
        val close = poll.copy(choices = listOf(PollChoice("a", "Finish the boss tonight", votes), PollChoice("b", "Explore", 100 - votes)))
        show { androidx.compose.foundation.layout.Box(Modifier.width(416.px)) { PollCard(close, nowMs = 0, Modifier, false, false, {}, {}) } }
        val at = compose.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        val picture = compose.onRoot().captureToImage().asAndroidBitmap()
        val edge = 24 + 368 * votes.toInt() / 100
        assertTrue("$text ($at) crosses the edge at $edge", at.left < edge - 8 && at.right > edge + 8)
        fun count(from: Int, to: Int, what: (Int) -> Boolean) =
            (from until to).sumOf { x -> (at.top.toInt() until at.bottom.toInt()).count { y -> what(android.graphics.Color.green(picture.getPixel(x, y))) } }
        assertTrue("dark on the share", count(at.left.toInt(), edge - 2) { it < 24 } > 10)
        assertEquals("dark on the dark rest", 0, count(edge + 2, at.right.toInt()) { it < 24 })
        assertTrue("light on the dark rest", count(edge + 2, at.right.toInt()) { it > 180 } > 10)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theLeadersNameReadsPastItsShare() = readableOnBothSides(votes = 55, text = "Finish the boss tonight")

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theLeadersPercentageReadsAcrossTheEdge() = readableOnBothSides(votes = 90, text = "90%")

    @Test
    fun aPollNobodyVotedInYetIsAllZeros() {
        showPoll(poll.copy(choices = listOf(PollChoice("a", "Glass dome", 0)), endsAtMs = null))
        seen("0%")
        seen("0 votes")
        seen("Poll")
    }

    @Test
    fun anOpenPredictionSaysWhenItCloses() {
        showPrediction()
        listOf("Prediction ·", "closes in 1:12", "Yes", "71%", "412K points · 318 people", "No", "29%", "168K points · 1 person").forEach(::seen)
    }

    /** The points take the form of what is read, 4,2K, and not of the 4 201 behind it. */
    @Test
    @Config(qualifiers = "ru-w960dp-h540dp-xhdpi")
    fun pointsWrittenShortTakeTheFormOfWhatIsRead() {
        showPoints(4_201)
        seen("4,2K баллов · 318 человек")
    }

    @Test
    @Config(qualifiers = "fr-w960dp-h540dp-xhdpi")
    fun aMillionPointsInFrenchTakeTheirOwnForm() {
        showPoints(1_250_000)
        seen("1,3M de points · 318 personnes")
    }

    @Test
    fun aLockedPredictionSaysSo() {
        showPrediction(prediction.copy(status = PredictionStatus.Locked))
        seen("Locked")
    }

    @Test
    fun aResolvedPredictionMarksTheWinner() {
        showPrediction(prediction.copy(status = PredictionStatus.Resolved, winningOutcomeId = "n"))
        seen("No wins")
        compose.onNodeWithContentDescription("Winner").assertExists()
    }

    /** A prediction can have ten outcomes: the card keeps to four, the winner among them. */
    @Test
    fun manyOutcomesKeepToFourAndTheWinner() {
        val outcomes = (1..10).map { PredictionOutcome("$it", "Outcome $it", 1_000L * it, it, "BLUE") }
        showPrediction(prediction.copy(outcomes = outcomes, status = PredictionStatus.Resolved, winningOutcomeId = "1"))
        seen("Outcome 1")
        seen("Outcome 10")
        seen("Outcome 8")
        notSeen("Outcome 7")
        seen("6 more")
    }

    /** Ten outcomes, nobody won: the four with most points as a group of 84 high rows, 8 apart, then "6 more". */
    @Test
    fun predictionShowsFourLargestThenMore() {
        val outcomes = (1..10).map { PredictionOutcome("$it", "Outcome $it", 1_000L * it, it, if (it % 2 == 0) "PINK" else "BLUE") }
        showPrediction(prediction.copy(outcomes = outcomes))
        listOf("Outcome 10", "Outcome 9", "Outcome 8", "Outcome 7", "6 more").forEach(::seen)
        listOf("Outcome 6", "Outcome 1").forEach(::notSeen)
        val rows = compose.onAllNodesWithTag("prediction-outcome").fetchSemanticsNodes().map { it.boundsInRoot }
        assertEquals(4, rows.size)
        rows.forEach { assertEquals(84f, it.height, 1f) }
        rows.zipWithNext().forEach { (a, b) -> assertEquals("rows are 8 apart", 8f, b.top - a.bottom, 1f) }
        val more = compose.onNodeWithText("6 more").fetchSemanticsNode().boundsInRoot
        assertTrue("under the last row", more.top >= rows.last().bottom)
    }

    @Test
    fun collapsedIsOneLine() {
        showPoll(collapsed = true)
        listOf("Poll ·", "Glass dome 62%", "0:42").forEach(::seen)
        notSeen("Which greenhouse next?")
        notSeen("Wooden barn")
    }

    @Test
    fun aCollapsedPredictionShowsItsWinner() {
        showPrediction(prediction.copy(status = PredictionStatus.Resolved, winningOutcomeId = "n"), collapsed = true)
        seen("No wins")
        notSeen("Will Luna finish today?")
    }

    @Test
    fun theButtonsShowOnlyWithTheControls() {
        showPoll(buttons = false)
        compose.onNodeWithContentDescription("Poll: collapse").assertDoesNotExist()
        compose.onNodeWithContentDescription("Poll: close").assertDoesNotExist()
    }

    @Test
    fun okOnCollapseAndClose() {
        showPoll(buttons = true)
        compose.onNodeWithContentDescription("Poll: collapse").requestFocus()
        compose.onNodeWithContentDescription("Poll: collapse").performKeyInput { pressKey(Key.DirectionCenter) }
        compose.onNodeWithContentDescription("Poll: close").requestFocus()
        compose.onNodeWithContentDescription("Poll: close").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(listOf("collapse", "close"), calls)
    }

    @Test
    fun collapsedTheButtonExpands() {
        showPoll(collapsed = true, buttons = true)
        compose.onNodeWithContentDescription("Poll: expand").assertExists()
        notSeen("0:42")
    }

    @Test
    fun thePointsClaimedAreSaid() {
        show { PointsClaimed(50, Modifier) }
        compose.onNodeWithContentDescription("+50 channel points").assertExists()
    }

    @Test
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun italianCopy() {
        show {
            androidx.compose.foundation.layout.Column {
                PointsClaimed(50, Modifier)
                PollCard(poll, nowMs = 0, Modifier, collapsed = false, buttons = true, onCollapse = {}, onClose = {})
                PredictionCard(prediction, nowMs = 0, Modifier, collapsed = false, buttons = false, onCollapse = {}, onClose = {})
            }
        }
        compose.onNodeWithContentDescription("+50 punti canale").assertExists()
        listOf("Sondaggio ·", "mancano 0:42", "1.284 voti", "Pronostico ·", "chiude tra 1:12", "412K punti · 318 persone", "168K punti · 1 persona").forEach(::seen)
        compose.onNodeWithContentDescription("Sondaggio: riduci").assertExists()
        compose.onNodeWithContentDescription("Sondaggio: chiudi").assertExists()
    }
}
