package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The streamer's picture, name, meta line and title over the video. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class PlayerInfoTest {
    @get:Rule val compose = createComposeRule()

    private val meta = "Grand Theft Auto V · Juegos de rol y aventura · 12,8 mil espectadores"
    private var typography = androidx.compose.material3.Typography()
    private var onSurfaceVariant = Color.Unspecified

    private fun styleOf(text: String): TextStyle =
        compose.onNodeWithText(text).fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.let {
            val out = mutableListOf<TextLayoutResult>()
            it(out)
            out.single().layoutInput.style
        }

    private fun picture(): @Composable (androidx.compose.ui.unit.Dp) -> Unit = { size -> Box(Modifier.size(size).testTag("picture")) }

    /**
     * Mockup "Player · chat beside video", from PlayerControls (`ControlsLayout.Beside`): the video is 1920 − the chat
     * (480, `ChatWidth.Normal`) wide; the info starts at 48 and the button group ends 56 before the chat's edge.
     */
    @Test
    fun longSpanishGameNameStaysOffTheButtons() {
        compose.setContent {
            XtraTvTheme {
                Box(Modifier.fillMaxSize()) {
                    Row(Modifier.width(1920.px - 480.px).padding(start = 48.px, end = 56.px), verticalAlignment = Alignment.CenterVertically) {
                        PlayerInfo("Streamer", meta, null, picture(), Modifier.weight(1f))
                        ButtonGroup(
                            listOf(
                                GroupButton(null, "Ocultar chat", "chat") {},
                                GroupButton(null, "Calidad: Automática", "quality") {},
                                GroupButton(null, "Info", "info") {},
                            ),
                            Modifier.testTag("buttons"),
                        )
                    }
                }
            }
        }
        val info = compose.onNodeWithText(meta).getBoundsInRoot()
        val buttons = compose.onNodeWithTag("buttons").getBoundsInRoot()
        assertTrue("meta ends at ${info.right}, buttons start at ${buttons.left}", info.right <= buttons.left)
        assertTrue("meta ends at ${info.right}", info.right <= 1312.px)
        assertTrue("the buttons stay inside the video, ending at ${buttons.right}", buttons.right <= 1920.px - 480.px - 56.px)
        // It is cut with an ellipsis, not wrapped under the name.
        assertEquals(1, compose.onNodeWithText(meta).fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.let {
            val out = mutableListOf<TextLayoutResult>()
            it(out)
            out.single().lineCount
        })
    }

    @Test
    fun theBlockSitsOnTheTokens() {
        compose.setContent {
            XtraTvTheme {
                typography = MaterialTheme.typography
                onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
                Box(Modifier.width(1000.px)) { PlayerInfo("Streamer", "Just Chatting · 980", null, picture(), badge = { Box(Modifier.size(60.px, 30.px).testTag("badge")) }) }
            }
        }
        compose.onNodeWithTag("picture").assertWidthIsEqualTo(88.px).assertHeightIsEqualTo(88.px)
        val picture = compose.onNodeWithTag("picture").getBoundsInRoot()
        val name = compose.onNodeWithText("Streamer").getBoundsInRoot()
        val meta = compose.onNodeWithText("Just Chatting · 980").getBoundsInRoot()
        assertEquals("picture to text", XtraTheme.space.cardText, name.left - picture.right)
        assertEquals("name to meta", XtraTheme.space.cardLines, meta.top - name.bottom)
        assertEquals(typography.headlineSmall.fontSize, styleOf("Streamer").fontSize)
        assertEquals(typography.bodySmall.fontSize, styleOf("Just Chatting · 980").fontSize)
        assertEquals(onSurfaceVariant, styleOf("Just Chatting · 980").color)
        assertTrue("the badge is above the name", compose.onNodeWithTag("badge").getBoundsInRoot().bottom <= name.top)
    }

    @Test
    fun overTheVideoItIsLargeAndShowsTheTitle() {
        compose.setContent {
            XtraTvTheme {
                typography = MaterialTheme.typography
                Box(Modifier.width(1000.px)) { PlayerInfo("Streamer", "meta", "The title of the video", picture(), large = true) }
            }
        }
        compose.onNodeWithTag("picture").assertWidthIsEqualTo(112.px)
        assertEquals(typography.headlineLarge.fontSize, styleOf("Streamer").fontSize)
        assertEquals(typography.bodyMedium.fontSize, styleOf("The title of the video").fontSize)
        val name = compose.onNodeWithText("Streamer").getBoundsInRoot()
        val title = compose.onNodeWithText("The title of the video").getBoundsInRoot()
        val meta = compose.onNodeWithText("meta").getBoundsInRoot()
        assertTrue(name.bottom <= title.top && title.bottom <= meta.top)
    }
}
