package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The chips as the design file draws them: the LIVE badge 38 high, the overlay chip 20 / 12 in, the preview chip 12 / 4 in. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChipsTest {
    @get:Rule val compose = createComposeRule()

    private fun insets(chip: String, text: String): List<Float> {
        val box = compose.onNodeWithTag(chip).getUnclippedBoundsInRoot()
        val label = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()
        return listOf(label.left - box.left, label.top - box.top).map { it.value }
    }

    @Test
    fun theLiveBadgeIs38High() {
        compose.setContent { XtraTvTheme { LiveBadge() } }
        compose.onNodeWithTag("live-badge").assertHeightIsEqualTo(38.px)
    }

    /** The schedule's segment under way: the same red badge, reading "Now". */
    @Test
    fun liveBadgeTakesALabel() {
        compose.setContent {
            XtraTvTheme {
                Column {
                    LiveBadge()
                    LiveBadge(label = "Now")
                }
            }
        }
        compose.onNodeWithText("LIVE").assertExists()
        compose.onNodeWithText("Now").assertHeightIsEqualTo(38.px)
    }

    @Test
    fun theOverlayChipIs20AcrossAnd12Down() {
        compose.setContent { XtraTvTheme { OverlayChip("Ad skipped", Modifier.testTag("chip")) } }
        val (left, top) = insets("chip", "Ad skipped")
        assertEquals("across", 20.px.value, left, 0.01f)
        assertEquals("down", 12.px.value, top, 0.5f)
    }

    @Test
    fun thePreviewChipIs12AcrossAnd4Down() {
        compose.setContent { XtraTvTheme { PreviewChip("1:12:03", Modifier.testTag("chip")) } }
        val (left, top) = insets("chip", "1:12:03")
        assertEquals("across", 12.px.value, left, 0.01f)
        assertEquals("down", 4.px.value, top, 0.5f)
    }
}
