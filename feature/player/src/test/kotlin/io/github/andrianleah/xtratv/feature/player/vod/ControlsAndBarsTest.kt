package io.github.andrianleah.xtratv.feature.player.vod

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.VideoFrame
import io.github.andrianleah.xtratv.feature.player.shared.Panel
import io.github.andrianleah.xtratv.feature.player.shared.PlaybackTime
import io.github.andrianleah.xtratv.feature.player.shared.SeekRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The player's controls and bars on the design system (docs/design-system.md): the past broadcast's and the clip's seek
 * bars are the wave, the buttons are one group with Pause its large member, and the info is `PlayerInfo`. A mockup px is
 * a device px here (960 × 540 dp at density 2), and Robolectric's test font has the glyphs of a 1 px width, so what is
 * asserted is positions, sizes and colours, not the width of text.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ControlsAndBarsTest {
    @get:Rule val compose = createComposeRule()

    private val details = VideoDetails(Video("1", "Cozy farm marathon", 18_000, null, 153_900, null, "lirik", "LIRIK"), "", null, null, null)

    private fun vodControls(beside: Boolean, paused: Boolean = false, hasChapters: Boolean = false) = compose.setContent {
        XtraTvTheme {
            VodControls(
                details = details, login = "lirik", beside = beside, clear = if (beside) VideoFrame(0, 135, 1440, 810) else VideoFrame(0, 0, 1920, 1080),
                time = PlaybackTime(40_000, 18_000_000), target = null, onTarget = {}, onSeek = {},
                paused = paused, onPlayPause = {}, storyboard = null, qualities = emptyList(), selected = null, speed = 1f,
                panel = Panel.None, onOpen = {}, moving = !paused, hasChapters = hasChapters,
            )
        }
    }

    private fun button(description: String): DpRect = compose.onNodeWithContentDescription(description).getUnclippedBoundsInRoot()

    /** Hide chat, quality, speed and info side by side with Pause, in one group: the same gap between them, one centre line, Pause the size of the others. */
    private fun assertOneGroupWithPause(chapters: Boolean = false) {
        val pause = button("Pause")
        val others = listOfNotNull("Chat", "Quality", "Speed", "Chapters".takeIf { chapters }, "Info").map(::button)
        val row = listOf(pause) + others
        assertEquals("Pause is a regular button: 80 px", 40f, pause.height.value, 0.5f)
        assertEquals("Pause is icon only: 28 + 30 + 28 px", 43f, pause.width.value, 0.5f)
        others.forEach { assertEquals("a regular button is 80 px", 40f, it.height.value, 0.5f) }
        row.forEach { assertEquals("one centre line", pause.top.value + 20f, (it.top.value + it.bottom.value) / 2, 0.5f) }
        row.zipWithNext().forEach { (a, b) -> assertEquals("one group: 8 px between the buttons", 4f, b.left.value - a.right.value, 0.5f) }
    }

    @Test
    fun controlsAreTheButtonGroup() {
        vodControls(beside = true)
        assertOneGroupWithPause()
    }

    private fun assertChaptersJoinTheGroup(beside: Boolean) {
        vodControls(beside = beside, hasChapters = true)
        assertOneGroupWithPause(chapters = true)
        compose.onNodeWithText("Chapters").assertExists()
        assertTrue(button("Speed").right.value < button("Chapters").left.value && button("Chapters").right.value < button("Info").left.value)
    }

    /** With chapters: Pause | Chat | quality | Speed | Chapters | Info, one group, and Chapters shows its name. */
    @Test
    fun theChaptersButtonJoinsTheGroupWithItsName() = assertChaptersJoinTheGroup(beside = true)

    @Test
    fun theChaptersButtonJoinsTheGroupOverTheVideoToo() = assertChaptersJoinTheGroup(beside = false)

    @Test
    fun controlsOverTheVideoAreTheButtonGroupToo() {
        vodControls(beside = false)
        assertOneGroupWithPause()
    }

    /** Over the video the buttons, with nothing around them, end inside the screen at 1048. */
    @Test
    fun theVodButtonsOverTheVideoEndInsideTheScreen() {
        vodControls(beside = false)
        val buttons = listOf("Pause", "Chat", "Quality", "Info").map(::button)
        buttons.forEach { assertTrue("every control is inside the 1080 px", it.bottom.value * 2 <= 1080f) }
        assertEquals("the buttons end at 1048", 1048f, button("Pause").bottom.value * 2, 0.5f)
    }

    @Test
    fun theClipButtonsOverTheVideoEndInsideTheScreen() {
        compose.setContent {
            XtraTvTheme {
                io.github.andrianleah.xtratv.feature.player.clip.ClipControls(
                    null, "lirik", "Clip", time = PlaybackTime(10_000, 30_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, speed = 1f, panel = Panel.None, onOpen = {}, moving = true,
                )
            }
        }
        assertTrue(button("Info").bottom.value * 2 <= 1080f)
        assertEquals("the buttons end at 1048", 1048f, button("Pause").bottom.value * 2, 0.5f)
    }

    /** A clip: Pause, Speed and Info in the one group, the bar over the video as a VOD's. */
    @Test
    fun aClipHasPauseSpeedAndInfoInTheGroupAndTheSameBar() {
        compose.setContent {
            XtraTvTheme {
                io.github.andrianleah.xtratv.feature.player.clip.ClipControls(
                    null, "lirik", "Clip", time = PlaybackTime(10_000, 30_000), target = null, onTarget = {}, onSeek = {},
                    paused = false, onPlayPause = {}, speed = 1f, panel = Panel.None, onOpen = {}, moving = true,
                )
            }
        }
        val pause = button("Pause")
        val speed = button("Speed")
        val info = button("Info")
        assertEquals(40f, pause.height.value, 0.5f)
        assertEquals(4f, speed.left.value - pause.right.value, 0.5f)
        assertEquals(4f, info.left.value - speed.right.value, 0.5f)
        val bar = compose.onNodeWithTag("seek-bar").getUnclippedBoundsInRoot()
        assertEquals(236 / 2f, bar.left.value, 0.1f)
        assertEquals(24f, bar.height.value, 0.1f)
    }

    @Test
    fun theLiveControlsAreTheGroupWithoutPause() {
        compose.setContent {
            XtraTvTheme {
                io.github.andrianleah.xtratv.feature.player.Controls(
                    io.github.andrianleah.xtratv.feature.player.watchedStream, "luna", emptyList(), null, Panel.None,
                    io.github.andrianleah.xtratv.feature.player.ControlsLayout.Beside, ChatSide.Right, chatWidth = 480, onOpen = {},
                )
            }
        }
        val row = listOf("Chat", "Quality", "Info").map(::button)
        row.forEach { assertEquals(40f, it.height.value, 0.5f) }
        row.zipWithNext().forEach { (a, b) -> assertEquals(4f, b.left.value - a.right.value, 0.5f) }
        // The buttons end 56 px before the chat's edge (x 1440).
        assertEquals((1440 - 56) / 2f, row.last().right.value, 0.5f)
    }

    /** The info is `PlayerInfo`: beside the chat the name is `headline-small` (44 px a line), over the video `headline-large` (58). */
    @Test
    fun theInfoIsPlayerInfo() {
        vodControls(beside = true)
        assertEquals(22f, compose.onNodeWithText("LIRIK").getUnclippedBoundsInRoot().height.value, 0.5f)
        compose.onNodeWithText("Cozy farm marathon").assertExists()
    }

    @Test
    fun theInfoOverTheVideoIsLarge() {
        vodControls(beside = false)
        assertEquals(29f, compose.onNodeWithText("LIRIK").getUnclippedBoundsInRoot().height.value, 0.5f)
        // The picture is 112 px: the text starts 108 + 112 + 16 px from the left, where the bar starts too.
        assertEquals(236 / 2f, compose.onNodeWithText("LIRIK").getUnclippedBoundsInRoot().left.value, 0.5f)
    }

    /** The live player over the video: an 88 px picture (the text starts 108 + 88 + 16 px in); past broadcasts and clips (the test above) 112. */
    @Test
    fun theLivePictureOverTheVideoIs88() {
        compose.setContent {
            XtraTvTheme {
                io.github.andrianleah.xtratv.feature.player.Controls(
                    io.github.andrianleah.xtratv.feature.player.watchedStream, "luna", emptyList(), null, Panel.None,
                    io.github.andrianleah.xtratv.feature.player.ControlsLayout.Full, ChatSide.Right, chatWidth = 480, onOpen = {},
                )
            }
        }
        assertEquals((108 + 88 + 16) / 2f, compose.onNodeWithText("Luna").getUnclippedBoundsInRoot().left.value, 0.5f)
    }

    @Composable
    private fun Bars(beside: Boolean, paused: Boolean, target: Long?) {
        Box(Modifier.size(1920.px, 1080.px).background(Color.Black)) {
            SeekRow(
                left = 0, right = if (beside) 1440 else 1920, beside = beside, time = PlaybackTime(9_000_000, 18_000_000), target = target,
                onTarget = {}, onSeek = {}, onPlayPause = {}, storyboard = null, barFocus = FocusRequester(), playing = !paused,
            )
        }
    }

    private fun draw(beside: Boolean, paused: Boolean, target: Long? = null): Bitmap {
        compose.mainClock.autoAdvance = false
        compose.setContent { XtraTvTheme { Bars(beside, paused, target) } }
        compose.mainClock.advanceTimeBy(2_000)
        return compose.onRoot().captureToImage().asAndroidBitmap()
    }

    /** How many px high the accent (`primary`) goes in the played part of the bar, left of the thumb. */
    private fun Bitmap.high(from: Int, to: Int): Int {
        val rows = (0 until height).filter { y -> (from until to step 3).any { x -> getPixel(x, y).let { android.graphics.Color.blue(it) > 150 && android.graphics.Color.green(it) < 140 } } }
        return if (rows.isEmpty()) 0 else rows.last() - rows.first() + 1
    }

    /** The bar sits in its 48 px row: its centre at 932 + 24 beside the chat, 864 + 24 over the video. */
    @Test
    fun theSeekBarIsInItsRow() {
        compose.setContent { XtraTvTheme { Bars(beside = false, paused = false, target = null) } }
        val over = compose.onNodeWithTag("seek-bar").getUnclippedBoundsInRoot()
        assertEquals(24f, over.height.value, 0.1f)
        assertEquals((864 + 24) / 2f, (over.top.value + over.bottom.value) / 2, 0.1f)
        assertEquals(236 / 2f, over.left.value, 0.1f)
        assertEquals((1920 - 236) / 2f, over.right.value, 0.1f)
    }

    /** Past broadcasts and clips: a wave while it plays, a line when it is paused or nobody is seeking it; and the wave stands still. */
    @Test
    fun pastAndClipSeekBarsAreTheWave() {
        val before = draw(beside = false, paused = false)
        val playing = before.high(250, 900)
        assertTrue("$playing px high: a wave", playing in 14..24)
        compose.mainClock.advanceTimeBy(700)
        assertTrue("the wave stands still", before.sameAs(compose.onRoot().captureToImage().asAndroidBitmap()))
    }

    @Test
    fun theBarIsALineWhilePausedOrSeeking() {
        val paused = draw(beside = false, paused = true).high(250, 900)
        assertTrue("$paused px high: a line", paused in 4..10)
    }

    @Test
    fun theBarIsALineWhileSeeking() {
        val seeking = draw(beside = true, paused = false, target = 6_000_000).high(160, 560)
        assertTrue("$seeking px high: a line", seeking in 4..10)
    }
}
