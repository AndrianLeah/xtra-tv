package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertTrue

/**
 * Every one of [texts] on [card] is laid out whole: its last line's bottom is inside the text's own box (a [androidx.compose.material3.Text]
 * given less room than its line needs clips the line), and the box is inside the card. Needs native graphics for real line heights.
 */
fun ComposeContentTestRule.assertTextLinesAreWhole(card: SemanticsNodeInteraction, vararg texts: String) {
    val bounds = card.getUnclippedBoundsInRoot()
    for (text in texts) {
        val node = onNodeWithText(text, useUnmergedTree = true)
        val box = node.getUnclippedBoundsInRoot()
        val results = mutableListOf<TextLayoutResult>()
        val _ = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val layout = results.single()
        val lastBottom = layout.getLineBottom(layout.lineCount - 1)
        assertTrue("$text: last line bottom $lastBottom px is below its box ${layout.size.height} px", lastBottom <= layout.size.height + 0.5f)
        assertTrue("$text: box bottom ${box.bottom} is below the card ${bounds.bottom}", box.bottom <= bounds.bottom)
    }
}
