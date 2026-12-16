package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.Color
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ResumePromptTest {
    @get:Rule val compose = createComposeRule()

    /** Pair 61: the message line takes the one dialog's body colour (as the sign-out dialog does), not the dimmer grey. */
    @Test
    fun messageLineHasTheDialogBodyColour() {
        var body = Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                body = MaterialTheme.colorScheme.onSecondaryContainer
                ResumePrompt(savedMs = 61_000, details = null, onResume = {}, onStartOver = {})
            }
        }
        compose.waitForIdle()
        val results = mutableListOf<TextLayoutResult>()
        val _ = compose.onNodeWithTag("resume-about").fetchSemanticsNode().config
            .getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!.invoke(results)
        assertEquals(body, results.single().layoutInput.style.color)
    }
}
