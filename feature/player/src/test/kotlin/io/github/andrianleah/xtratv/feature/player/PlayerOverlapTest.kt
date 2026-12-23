package io.github.andrianleah.xtratv.feature.player

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.toSize
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatWidth
import io.github.andrianleah.xtratv.feature.player.chat.clearOfChat
import io.github.andrianleah.xtratv.feature.player.shared.Panel
import io.github.andrianleah.xtratv.feature.player.shared.PlaybackTime
import io.github.andrianleah.xtratv.feature.player.vod.VodControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * The player's controls in each of the app's 15 languages, with texts as wide as on a TV: no text runs into a button
 * (spec 16.5: Polish and Dutch on past broadcasts with the Wide chat; Spanish, Portuguese and Polish on lives with a long
 * game name). One composition, whose language and controls change in turn.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerOverlapTest {
    @get:Rule val compose = createComposeRule()

    /** English, then the 14 `values-*` folders TranslationsTest checks. */
    private val languages = listOf("en", "it", "es", "pt", "fr", "de", "nl", "pl", "tr", "ru", "uk", "ja", "ko", "zh-Hans", "zh-Hant")

    private val game = "Warhammer 40,000: Space Marine 2 - Ultramarines Chronicles X"

    private val stream = LiveStream(
        "42", "lunaplays", "lunaplays", null, "Cozy farm marathon, day 3: finishing the greenhouse", game, 4_200, null, null,
    )

    private val details = VideoDetails(Video("1", "Cozy farm marathon, day 3: finishing the greenhouse", 18_000, null, 153_900, null, "lunaplays", "lunaplays"), "", null, null, null)

    private val qualities = listOf(Quality(1080, 60f), Quality(720, 60f), Quality(480, 30f))

    private enum class Case { PastBesideWide, PastOverWide, LiveBesideWide, LiveBesideNormal, LiveOverWide, LiveFull, LiveBehindBesideWide }

    @Composable
    private fun InLanguage(tag: String, content: @Composable () -> Unit) {
        val base = LocalContext.current
        val configuration = remember(tag) { Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) } }
        val context = remember(tag) { base.createConfigurationContext(configuration) }
        CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides configuration, LocalResources provides context.resources, content = content)
    }

    @Composable
    private fun Shown(case: Case) {
        val follow = FollowState.Shown("42", followed = false)
        when (case) {
            Case.PastBesideWide, Case.PastOverWide -> {
                val beside = case == Case.PastBesideWide
                VodControls(
                    details = details, login = "lunaplays", beside = beside,
                    clear = clearOfChat(beside, chatShown = true, ChatSide.Right, ChatWidth.Wide.px),
                    time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, storyboard = null, qualities = qualities, selected = qualities.first(), speed = 1.5f,
                    panel = Panel.None, onOpen = {}, moving = true, hasChapters = true,
                )
            }
            else -> {
                val layout = when (case) {
                    Case.LiveOverWide -> ControlsLayout.OverWithChat
                    Case.LiveFull -> ControlsLayout.Full
                    else -> ControlsLayout.Beside
                }
                val width = if (case == Case.LiveBesideNormal) ChatWidth.Normal else ChatWidth.Wide
                val live = if (case == Case.LiveBehindBesideWide) {
                    LiveBarState(LivePosition.Behind(BehindReason.Rewind), time = PlaybackTime(7_270_000, 11_200_000, 3_930_000), canRewind = true)
                } else {
                    LiveBarState(canRewind = true)
                }
                Controls(
                    stream, "lunaplays", qualities, qualities.first(), Panel.None, layout, ChatSide.Right, width.px, onOpen = {},
                    live = live, follow = follow,
                )
            }
        }
    }

    private val SemanticsNode.bounds: Rect get() = Rect(positionInRoot, size.toSize())

    private fun SemanticsNode.inside(other: SemanticsNode): Boolean = generateSequence(parent) { it.parent }.any { it.id == other.id }

    /** Its text, or its description, or the first a node inside it has (a button's are on its label and icon). */
    private fun SemanticsNode.what(): String =
        config.getOrNull(SemanticsProperties.Text)?.joinToString() ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: children.asSequence().map { it.what() }.firstOrNull { !it.startsWith("node ") } ?: "node $id"

    @Test
    fun noTextOverlapsAButtonInAnyLanguage() {
        var language by mutableStateOf(languages.first())
        var case by mutableStateOf(Case.entries.first())
        compose.setContent { XtraTvTheme { InLanguage(language) { Shown(case) } } }
        assertEquals("the game's name is 60 characters", 60, game.length)
        val problems = mutableListOf<String>()
        val english = mutableMapOf<Case, List<String>>()
        for (tag in languages) {
            for (shown in Case.entries) {
                language = tag
                case = shown
                compose.waitForIdle()
                val nodes = compose.onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true).fetchSemanticsNodes()
                val buttons = nodes.filter { SemanticsActions.OnClick in it.config }
                val texts = nodes.filter { SemanticsProperties.Text in it.config }
                // The texts are this language's: a missing translation would pass for English.
                val words = texts.map { it.what() }
                if (tag == "en") english[shown] = words else assertNotEquals("$tag $shown is not translated", english[shown], words)
                for (text in texts) for (button in buttons) {
                    if (!text.inside(button) && text.bounds.overlaps(button.bounds)) {
                        problems += "$tag $shown: \"${text.what()}\" ${text.bounds} runs into the button \"${button.what()}\" ${button.bounds}"
                    }
                }
            }
        }
        assertEquals(problems.joinToString("\n"), 0, problems.size)
    }
}
