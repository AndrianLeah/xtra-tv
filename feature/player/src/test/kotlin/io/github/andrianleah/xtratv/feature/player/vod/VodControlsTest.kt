package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.TextLayoutResult
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.assertTheBlockIsAboveTheTitle
import io.github.andrianleah.xtratv.feature.player.assertTheLineIsWhole
import io.github.andrianleah.xtratv.feature.player.assertTheTopScrimIsNotShown
import io.github.andrianleah.xtratv.feature.player.blockIsAboveTheTitle
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame
import io.github.andrianleah.xtratv.feature.player.shared.Panel
import io.github.andrianleah.xtratv.feature.player.shared.PlaybackTime
import io.github.andrianleah.xtratv.feature.player.widestName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "it-w960dp-h540dp-xhdpi")
class VodControlsTest {
    @get:Rule val compose = createComposeRule()

    /** The normal chat's video ends at 945, past the bar's top (932): the scrim, 260 high, ends there over the video's width. */
    @Test
    fun theScrimLiesUnderTheBarBesideTheNormalChat() {
        compose.setContent {
            XtraTvTheme {
                VodControls(
                    details = null, login = "lirik", beside = true, clear = VideoFrame(0, 135, 1440, 810),
                    time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, storyboard = null, qualities = emptyList(), selected = null, speed = 1f,
                    panel = Panel.None, onOpen = {}, moving = true,
                )
            }
        }
        val scrim = compose.onNodeWithTag("scrim-beside").getBoundsInRoot()
        assertEquals(listOf(0f, 342.5f, 720f, 472.5f), listOf(scrim.left.value, scrim.top.value, scrim.right.value, scrim.bottom.value))
    }

    /** The past broadcast's title row stands at 44 beside every chat width, as the live one does (1 px = 0.5 dp at this test's scale). */
    @Test
    fun theTitleRowStandsAt44BesideEveryChat() {
        val video = mutableStateOf(VideoFrame(0, 108, 1536, 864))
        compose.setContent {
            XtraTvTheme {
                VodControls(
                    details = null, login = "lirik", beside = true, clear = video.value,
                    time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, storyboard = null, qualities = emptyList(), selected = null, speed = 1f,
                    panel = Panel.None, onOpen = {}, moving = true,
                )
            }
        }
        for (frame in listOf(VideoFrame(0, 108, 1536, 864), VideoFrame(0, 135, 1440, 810), VideoFrame(0, 162, 1344, 756))) {
            compose.runOnIdle { video.value = frame }
            compose.waitForIdle()
            assertEquals("video ${frame.width}", 22f, compose.onNodeWithTag("title-row").getBoundsInRoot().top.value, 0.51f)
        }
    }

    /** "TRASMISSIONE PASSATA" is longer than the English badge and ran into the title on the emulator: the title follows it. */
    @Test
    fun theTitleStartsAfterTheBadge() {
        val details = VideoDetails(Video("1", "NEXT STREAM WEDNESDAY", 18_000, null, 153_900, null, "lirik", "LIRIK"), "", null, null, null)
        compose.setContent {
            XtraTvTheme {
                VodControls(
                    details = details, login = "lirik", beside = true, clear = VideoFrame(0, 135, 1440, 810),
                    time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, storyboard = null, qualities = emptyList(), selected = null, speed = 1f,
                    panel = Panel.None, onOpen = {}, moving = true,
                )
            }
        }
        val badge = compose.onNodeWithText("TRASMISSIONE PASSATA").getBoundsInRoot()
        val title = compose.onNodeWithText("NEXT STREAM WEDNESDAY").getBoundsInRoot()
        // The badge's own padding (12 px, `chip-x`) then the 16 px gap (`player-title-gap`): 14 dp at this test's scale (1 px = 0.5 dp).
        // Robolectric measures the app's fonts far too narrow, so the overlap itself cannot show here: the title
        // must follow the badge, not sit at a fixed x.
        assertEquals(badge.right.value + 14f, title.left.value, 1f)
    }

    private fun show(beside: Boolean) = compose.setContent {
        XtraTvTheme {
            VodControls(
                details = null, login = "lirik", beside = beside, clear = if (beside) VideoFrame(0, 135, 1440, 810) else VideoFrame(0, 0, 1920, 1080),
                time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                paused = false, onPlayPause = {}, storyboard = null, qualities = emptyList(), selected = null, speed = 1f,
                panel = Panel.None, onOpen = {}, moving = true,
            )
        }
    }

    /** Pause is a member of the group like the others: 80 px high (1 px = 0.5 dp here). */
    private fun pauseIsTheSizeOfChat(beside: Boolean) {
        show(beside)
        compose.waitForIdle()
        val pause = compose.onNodeWithContentDescription("Pausa").getUnclippedBoundsInRoot()
        val chat = compose.onNodeWithContentDescription("Chat").getUnclippedBoundsInRoot()
        assertEquals(chat.bottom.value - chat.top.value, pause.bottom.value - pause.top.value, 0.01f)
        assertEquals(40f, pause.bottom.value - pause.top.value, 0.01f)
    }

    @Test
    fun pauseIsTheSizeOfTheOtherButtonsBesideTheChat() = pauseIsTheSizeOfChat(beside = true)

    @Test
    fun pauseIsTheSizeOfTheOtherButtonsOverTheVideo() = pauseIsTheSizeOfChat(beside = false)

    /** Beside the chat the buttons start 8 px under the bar (980) and end by 1068; over the video their top is 968. */
    @Test
    fun theButtonsStandClearOfTheBar() {
        show(beside = true)
        compose.waitForIdle()
        for (description in listOf("Pausa", "Chat", "Informazioni")) {
            val button = compose.onNodeWithContentDescription(description).getUnclippedBoundsInRoot()
            assertTrue("$description top ${button.top}", button.top.value >= (980 + 8) / 2f - 0.01f)
            assertTrue("$description bottom ${button.bottom}", button.bottom.value <= 1068 / 2f + 0.01f)
        }
    }

    @Test
    fun theButtonsOverTheVideoStartAt968() {
        show(beside = false)
        compose.waitForIdle()
        assertEquals(968 / 2f, compose.onNodeWithContentDescription("Pausa").getUnclippedBoundsInRoot().top.value, 0.51f)
    }

    private val qualities = listOf(Quality(1080, 60f), Quality(720, 60f))

    /** Beside the wide chat the video is 1344 × 756 from 162 (1 px = 0.5 dp here). */
    private val wide = VideoFrame(0, 162, 1344, 756)

    /** The past broadcast PlayerOverlapTest shows, of the channel [name], streamed at [createdAt], 18K views. */
    private fun pastBroadcast(name: String = "lunaplays", createdAt: String? = null) =
        VideoDetails(Video("1", "Cozy farm marathon, day 3: finishing the greenhouse", 18_000, createdAt, 18_000, null, name.lowercase(), name), "", null, null, null)

    /** [details] beside the chat, the video at [video]; with [hasChapters] the group has its six buttons. Keys, as on a TV. */
    private fun showBeside(details: VideoDetails, video: VideoFrame = wide, hasChapters: Boolean = true) = compose.setContent {
        val inputMode = LocalInputModeManager.current
        SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
        XtraTvTheme {
            VodControls(
                details = details, login = details.video.channelLogin, beside = true, clear = video,
                time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                paused = false, onPlayPause = {}, storyboard = null, qualities = qualities, selected = qualities.first(), speed = 1.5f,
                panel = Panel.None, onOpen = {}, moving = true, hasChapters = hasChapters,
            )
        }
    }

    private fun layoutOf(text: String): TextLayoutResult {
        val out = mutableListOf<TextLayoutResult>()
        val _ = compose.onNodeWithText(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(out)
        return out.single()
    }

    /**
     * Mockup "Past broadcast — chat Wide": in Dutch the six buttons left the name an ellipsis. The block goes above the
     * title row with its name whole, the two inside the band above the video (162), and the buttons alone are centred
     * under the video.
     */
    @Test
    @Config(qualifiers = "nl-w960dp-h540dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun besideTheWideChatInDutchTheChannelGoesAboveTheTitle() {
        showBeside(pastBroadcast())
        compose.waitForIdle()
        assertFalse("the name is whole", layoutOf("lunaplays").isLineEllipsized(0))
        compose.assertTheBlockIsAboveTheTitle("lunaplays")
        val title = compose.onNodeWithTag("title-row").getUnclippedBoundsInRoot()
        assertTrue("the title row ends at ${title.bottom}", title.bottom.value <= 162 / 2f + 0.01f)
        val first = compose.onNodeWithContentDescription("Pauzeren").getUnclippedBoundsInRoot()
        val last = compose.onNodeWithContentDescription("Info").getUnclippedBoundsInRoot()
        assertEquals("the buttons' centre", 1344 / 4f, (first.left.value + last.right.value) / 2, 0.51f)
    }

    /**
     * On the emulator "qoqsik" fit beside the six buttons but the details under it ("2 giorni fa · 117,4K vi…") were cut:
     * on a past broadcast the details count too, so the block goes above the title and shows both whole.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun besideTheWideChatALongDetailsLineMovesTheBlock() {
        val details = VideoDetails(
            Video("1", "Cozy farm marathon", 18_000, Instant.now().minus(Duration.ofDays(2)).minusSeconds(60).toString(), 117_400, null, "qoqsik", "qoqsik"),
            "", null, null, null,
        )
        showBeside(details)
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle("qoqsik")
        compose.assertTheLineIsWhole("2 giorni fa · 117,4K visualizzazioni")
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().let { listOf(it.left.value, it.top.value, it.right.value, it.bottom.value) }

    /**
     * Mockup "chat Normal, the block above the title": the title row (to 154) lies on the video (from 135), so a scrim
     * `scrim-beside` high starts at the video's top, the video's width: the one under the bar, mirrored.
     */
    @Test
    @Config(qualifiers = "nl-w960dp-h540dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aMovedTitleRowOnTheVideoGetsAScrimAtItsTopBesideTheNormalChat() {
        showBeside(pastBroadcast(widestName), VideoFrame(0, 135, 1440, 810))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        assertEquals(listOf(0f, 135 / 2f, 1440 / 2f, (135 + 260) / 2f), bounds("scrim-top"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theTopScrimStartsAtTheVideoBesideTheNarrowChat() {
        showBeside(pastBroadcast(widestName), VideoFrame(0, 108, 1536, 864))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        assertEquals(listOf(0f, 108 / 2f, 1536 / 2f, (108 + 260) / 2f), bounds("scrim-top"))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theTopScrimFollowsTheVideoWithTheChatOnTheLeft() {
        showBeside(pastBroadcast(widestName), VideoFrame(480, 135, 1440, 810))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        assertEquals(listOf(480 / 2f, 135 / 2f, 1920 / 2f, (135 + 260) / 2f), bounds("scrim-top"))
    }

    /** Beside the wide chat the moved title row ends at 154, above the video (162): nothing to lay a scrim under. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun noTopScrimBesideTheWideChat() {
        showBeside(pastBroadcast(widestName))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        compose.assertTheTopScrimIsNotShown()
    }

    @Test
    @Config(qualifiers = "en-w960dp-h540dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun noTopScrimWhereTheBlockStaysBelow() {
        showBeside(pastBroadcast(), VideoFrame(0, 135, 1440, 810), hasChapters = false)
        compose.waitForIdle()
        compose.assertTheTopScrimIsNotShown()
    }

    /** The scrim is placed first, so the block and the title row lie over it and stay readable. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theTopScrimLiesUnderTheBlockAndTheTitleRow() {
        showBeside(pastBroadcast(widestName), VideoFrame(0, 135, 1440, 810))
        compose.waitForIdle()
        val tags = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag] }
        val scrim = tags.indexOf("scrim-top")
        assertTrue("$tags", scrim >= 0 && scrim < tags.indexOf("channel-block") && scrim < tags.indexOf("title-row"))
    }

    /** Beside the normal chat, without chapters, the five buttons leave the name its room: the block stays in the band under the bar (988 on). */
    @Test
    @Config(qualifiers = "en-w960dp-h540dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun besideTheNormalChatWithoutChaptersTheChannelStaysBelow() {
        showBeside(pastBroadcast(), VideoFrame(0, 135, 1440, 810), hasChapters = false)
        compose.waitForIdle()
        val name = compose.onNodeWithText("lunaplays").getUnclippedBoundsInRoot()
        assertTrue("the name starts at ${name.top}", name.top.value >= 988 / 2f - 0.01f)
    }

    /** The details counting must not push a short name with short details off the band under the bar: English, the Normal chat, no chapters. */
    @Test
    @Config(qualifiers = "en-w960dp-h540dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun besideTheNormalChatShortDetailsKeepTheBlockBelow() {
        val details = VideoDetails(Video("1", "Cozy farm", 18_000, Instant.now().minus(Duration.ofDays(2)).minusSeconds(60).toString(), 18_000, null, "luna", "luna"), "", null, null, null)
        showBeside(details, VideoFrame(0, 135, 1440, 810), hasChapters = false)
        compose.waitForIdle()
        val name = compose.onNodeWithText("luna").getUnclippedBoundsInRoot()
        assertTrue("the name starts at ${name.top}", name.top.value >= 988 / 2f - 0.01f)
    }

    /** Above the title the block keeps to the video's width, so even Twitch's widest name ends inside it, never under the chat. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aLongNameEndsWithinTheVideo() {
        showBeside(pastBroadcast(widestName))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        val block = compose.onNodeWithTag("channel-block").getUnclippedBoundsInRoot()
        assertEquals("the block ends a margin before the video's end", (1344 - 56) / 2f, block.right.value, 0.51f)
        val shown = compose.onNodeWithText(widestName).getUnclippedBoundsInRoot()
        assertTrue("the name ends at ${shown.right}, the block at ${block.right}", shown.right.value <= block.right.value + 0.01f)
    }

    /** The badge says "PAST BROADCAST": the details under the name leave it out, beside the chat and over the video alike. */
    @Test
    @Config(qualifiers = "en-w960dp-h540dp-xhdpi")
    fun theDetailsLeaveOutPastBroadcast() {
        val details = pastBroadcast(createdAt = Instant.now().minus(Duration.ofDays(2)).minusSeconds(60).toString())
        val beside = mutableStateOf(true)
        compose.setContent {
            XtraTvTheme {
                VodControls(
                    details = details, login = "lunaplays", beside = beside.value, clear = if (beside.value) wide else VideoFrame(0, 0, 1920, 1080),
                    time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, storyboard = null, qualities = emptyList(), selected = null, speed = 1f,
                    panel = Panel.None, onOpen = {}, moving = true,
                )
            }
        }
        for (where in listOf(true, false)) {
            compose.runOnIdle { beside.value = where }
            compose.waitForIdle()
            compose.onNodeWithText("2 days ago · 18K views").assertExists()
            compose.onNodeWithText("Past broadcast", substring = true).assertDoesNotExist()
        }
    }

    /** Moving the block only places it elsewhere: when the controls open the focus is on the bar, as ever. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theFocusStartsOnTheBarWhenTheBlockMoves() {
        showBeside(pastBroadcast(widestName))
        compose.waitForIdle()
        compose.assertTheBlockIsAboveTheTitle(widestName)
        compose.onNodeWithTag("seek-bar").assertIsFocused()
    }

    /**
     * Where the block stands never depends on where the focus is. Either side of the narrowest video beside which
     * "lunaplays" fits under the bar, with five buttons or six, the focus going from the bar to Pause leaves the block
     * where it was, on every frame of the buttons' widening.
     */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theFocusComingToTheButtonsLeavesTheBlockWhereItIs() {
        val width = mutableIntStateOf(1344)
        val chapters = mutableStateOf(true)
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme {
                VodControls(
                    details = pastBroadcast(), login = "lunaplays", beside = true, clear = VideoFrame(0, 162, width.intValue, 756),
                    time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, storyboard = null, qualities = qualities, selected = qualities.first(), speed = 1.5f,
                    panel = Panel.None, onOpen = {}, moving = true, hasChapters = chapters.value,
                )
            }
        }
        // Whether the block is above the title with the video that many px wide and the focus on the bar, settled.
        fun movedAt(video: Int): Boolean {
            compose.runOnIdle { width.intValue = video }
            compose.onNodeWithTag("seek-bar").requestFocus()
            compose.waitForIdle()
            return compose.blockIsAboveTheTitle("lunaplays")
        }
        for (withChapters in listOf(true, false)) {
            compose.runOnIdle { chapters.value = withChapters }
            var above = 800
            var below = 1920
            assertTrue(movedAt(above))
            assertFalse(movedAt(below))
            while (below - above > 1) {
                val middle = (above + below) / 2
                if (movedAt(middle)) above = middle else below = middle
            }
            for (video in listOf(above, below)) {
                val moved = movedAt(video)
                compose.mainClock.autoAdvance = false
                compose.onNodeWithContentDescription("Pausa").requestFocus()
                repeat(40) { frame ->
                    compose.mainClock.advanceTimeByFrame()
                    assertEquals("chapters $withChapters, video $video px, frame $frame", moved, compose.blockIsAboveTheTitle("lunaplays"))
                }
                compose.mainClock.autoAdvance = true
            }
        }
    }
}
