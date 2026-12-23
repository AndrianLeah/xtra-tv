package io.github.andrianleah.xtratv.feature.player.chat

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.chat.ChatEvent
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.Emote
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.chat.FfzEffects
import io.github.andrianleah.xtratv.core.chat.Part
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.designsystem.pxSp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChatPanelTest {
    @get:Rule val compose = createComposeRule()

    private val zone = TimeZone.getDefault()
    @Before fun utc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    @After fun restore() = TimeZone.setDefault(zone)

    private fun message(id: String, text: String, login: String = "luna", sentAt: Long = 0, deleted: Boolean = false) =
        ChatLine(id, "Luna", 0xFFFF4500, emptyList(), listOf(Part.Text(text)), false, null, login = login, sentAt = sentAt, deleted = deleted)

    @Test
    fun messageTimeShowsBeforeTheName() {
        val at = Instant.parse("2026-12-13T14:05:32Z").toEpochMilli()
        var style by mutableStateOf(ChatStyle(time = MessageTime.Seconds))
        compose.setContent { XtraTvTheme { ChatPanel(listOf(message("1", "hello", sentAt = at)), style) } }
        compose.onNodeWithText("14:05:32", substring = true).assertExists()

        style = ChatStyle(time = MessageTime.Off)
        compose.onNodeWithText("14:05:32", substring = true).assertDoesNotExist()
    }

    @Test
    fun deletedShownAsAPlaceholder() {
        var style by mutableStateOf(ChatStyle(deleted = DeletedMessages.Show))
        compose.setContent { XtraTvTheme { ChatPanel(listOf(message("1", "secret words", deleted = true)), style) } }
        compose.onNodeWithText("message deleted", substring = true).assertExists()
        compose.onNodeWithText("secret words", substring = true).assertDoesNotExist()

        style = ChatStyle(deleted = DeletedMessages.Hide)
        compose.onNodeWithText("Luna", substring = true).assertDoesNotExist()
    }

    @Test
    fun noticesAndBotsCanBeHidden() {
        val notice = ChatLine("n", "", 0, emptyList(), emptyList(), false, ChatEvent.Notice("sabbia gifted 5 subs", null))
        val lines = listOf(notice, message("b", "!commands", login = "nightbot"), message("u", "hi there"))
        compose.setContent { XtraTvTheme { ChatPanel(lines, ChatStyle(notices = false, bots = false)) } }
        compose.onNodeWithText("sabbia gifted 5 subs").assertDoesNotExist()
        compose.onNodeWithText("!commands", substring = true).assertDoesNotExist()
        compose.onNodeWithText("hi there", substring = true).assertExists()
    }

    @Test
    fun showsNameMessageAndNotice() {
        val sourPls = Emote("SourPls", "https://cdn.test/SourPls", true, false, EmoteSource.Bttv)
        val lines = listOf(
            ChatLine("1", "Luna", 0xFFFF4500, emptyList(), listOf(Part.Text("hello "), Part.EmoteImage(sourPls, emptyList())), false, null),
            ChatLine("n", "", 0, emptyList(), emptyList(), false, ChatEvent.Notice("sabbia gifted 5 subs", null)),
        )
        compose.setContent { XtraTvTheme { ChatPanel(lines, ChatStyle()) } }

        compose.onNodeWithText("Luna", substring = true).assertExists()
        compose.onNodeWithText("hello", substring = true).assertExists()
        compose.onNodeWithContentDescription("SourPls").assertExists()
        compose.onNodeWithText("sabbia gifted 5 subs").assertExists()
    }

    /** A reversed, keyed list would keep its old first line in view as new lines arrive (the chat looked frozen). */
    @Test
    fun theNewestLineStaysInView() {
        fun line(n: Int) = ChatLine("m$n", "Luna", 0xFFFF4500, emptyList(), listOf(Part.Text("message $n")), false, null)
        var lines by mutableStateOf((1..40).map(::line))
        compose.setContent { XtraTvTheme { ChatPanel(lines, ChatStyle()) } }
        compose.waitForIdle()

        lines = lines + line(41)
        compose.waitForIdle()

        compose.onNodeWithText("message 41", substring = true).assertIsDisplayed()
    }

    @Test
    fun noticeShowsTheEmotesInItsText() {
        val dink = Emote("dinkFR", "https://cdn.test/dinkFR", false, false, EmoteSource.SevenTv)
        val notice = ChatEvent.Notice("", "check it out dinkFR")
        val lines = listOf(ChatLine("n", "", 0, emptyList(), listOf(Part.Text("check it out "), Part.EmoteImage(dink, emptyList())), false, notice))
        compose.setContent { XtraTvTheme { ChatPanel(lines, ChatStyle()) } }

        compose.onNodeWithContentDescription("dinkFR").assertExists()
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
    private fun shortMessage(n: Int, seq: Long) = message("s$n", "word$n").copy(seq = seq)

    /** The colour of the pixel at ([x], [y]) of the chat column, as the picture of it shows. */
    private fun pixel(picture: android.graphics.Bitmap, x: Int, y: Int) = androidx.compose.ui.graphics.Color(picture.getPixel(x, y))

    /**
     * With alternate rows on, a short message's shade runs from one side of the chat column to the other, its words
     * `chatX` in. The shade is read from the picture: `surfaceContainerLow` at both ends of the shaded line (an odd
     * `seq`), the column's own background at both ends of the line that is not shaded.
     */
    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun aShortShadedRowSpansTheColumn() {
        var shade = androidx.compose.ui.graphics.Color.Unspecified
        var plain = androidx.compose.ui.graphics.Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                shade = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow
                plain = androidx.compose.material3.MaterialTheme.colorScheme.background
                ChatPanel(listOf(shortMessage(1, 1), shortMessage(2, 2)), ChatStyle(alternateRows = true))
            }
        }
        compose.waitForIdle()
        val column = bounds("chat-lines")
        val shaded = compose.onNodeWithText("word1", substring = true).fetchSemanticsNode().boundsInRoot
        val unshaded = compose.onNodeWithText("word2", substring = true).fetchSemanticsNode().boundsInRoot
        val picture = compose.onNodeWithTag("chat-lines").captureToImage().asAndroidBitmap()
        // A few pixels in from each edge: the hairline sits on the one next to the video.
        val left = 4
        val right = picture.width - 5
        val shadedY = ((shaded.top + shaded.bottom) / 2 - column.top).toInt()
        val unshadedY = ((unshaded.top + unshaded.bottom) / 2 - column.top).toInt()
        assertEquals("the shade at the left end", shade, pixel(picture, left, shadedY))
        assertEquals("the shade at the right end", shade, pixel(picture, right, shadedY))
        assertEquals("no shade on the other line, left", plain, pixel(picture, left, unshadedY))
        assertEquals("no shade on the other line, right", plain, pixel(picture, right, unshadedY))
        assertEquals("the words stay chatX in", 32f, shaded.left - column.left, 0.5f)
    }

    /** A shaded row's colour takes half the line spacing above and below the words: neighbours' shades meet in the middle of the gap. */
    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun aShadedRowTakesHalfTheSpacing() {
        var shade = androidx.compose.ui.graphics.Color.Unspecified
        compose.setContent {
            XtraTvTheme {
                shade = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow
                ChatPanel(listOf(shortMessage(1, 0), shortMessage(2, 1), shortMessage(3, 2)), ChatStyle(alternateRows = true, lineSpacing = LineSpacing.Relaxed))
            }
        }
        compose.waitForIdle()
        val half = LineSpacing.Relaxed.px / 2
        val above = compose.onNodeWithText("word1", substring = true).fetchSemanticsNode().boundsInRoot
        val text = compose.onNodeWithText("word2", substring = true).fetchSemanticsNode().boundsInRoot
        val below = compose.onNodeWithText("word3", substring = true).fetchSemanticsNode().boundsInRoot
        val picture = compose.onNodeWithTag("chat-lines").captureToImage().asAndroidBitmap()
        val top = compose.onNodeWithTag("chat-lines").fetchSemanticsNode().boundsInRoot.top
        fun shaded(y: Float) = pixel(picture, 4, (y - top).toInt()) == shade
        assertTrue("shaded just above the words' top, by half the spacing", shaded(text.top - half + 1) && !shaded(text.top - half - 2))
        assertTrue("shaded just below the words' bottom, by half the spacing", shaded(text.bottom + half - 2) && !shaded(text.bottom + half + 1))
        assertTrue("the line above is not shaded", !shaded((above.top + above.bottom) / 2))
        assertTrue("the line below is not shaded", !shaded((below.top + below.bottom) / 2))
    }

    /** The newest line's bottom is the column's bottom padding above the column's bottom, shaded rows or not, a card over the chat's top or not. */
    @Test
    fun theNewestLineStaysPut() {
        var expected = mutableMapOf<ChatPosition, Float>()
        var style by mutableStateOf(ChatStyle())
        var taken by mutableStateOf<androidx.compose.ui.unit.Dp?>(null)
        compose.setContent {
            XtraTvTheme {
                val density = androidx.compose.ui.platform.LocalDensity.current
                expected[ChatPosition.Beside] = with(density) { io.github.andrianleah.xtratv.core.designsystem.XtraTheme.space.chatY.toPx() }
                expected[ChatPosition.OverSeeThrough] = with(density) { io.github.andrianleah.xtratv.core.designsystem.XtraTheme.space.chatYOver.toPx() }
                expected[ChatPosition.OverSolid] = expected.getValue(ChatPosition.OverSeeThrough)
                ChatPanel(listOf(shortMessage(1, 0), shortMessage(2, 1)), style, Modifier.testTag("chat-panel"), taken)
            }
        }
        for (position in ChatPosition.entries) for (alternate in listOf(false, true)) for (card in listOf(null, 240.px)) {
            style = ChatStyle(position = position, alternateRows = alternate, lineSpacing = LineSpacing.Relaxed)
            taken = card
            compose.waitForIdle()
            val panel = bounds("chat-panel")
            val newest = compose.onNodeWithText("word2", substring = true).fetchSemanticsNode().boundsInRoot
            assertEquals("$position alternate=$alternate card=$card", expected.getValue(position), panel.bottom - newest.bottom, 1f)
        }
    }

    /** The space between two messages' words is the line spacing, shaded rows or not. */
    @Test
    fun rowsKeepTheirSpacing() {
        val lines = listOf(shortMessage(1, 0), shortMessage(2, 1))
        var style by mutableStateOf(ChatStyle())
        compose.setContent { XtraTvTheme { ChatPanel(lines, style) } }
        for (alternate in listOf(false, true)) for (spacing in LineSpacing.entries) {
            style = ChatStyle(alternateRows = alternate, lineSpacing = spacing)
            compose.waitForIdle()
            val older = compose.onNodeWithText("word1", substring = true).fetchSemanticsNode().boundsInRoot
            val newer = compose.onNodeWithText("word2", substring = true).fetchSemanticsNode().boundsInRoot
            assertEquals("alternate=$alternate $spacing", spacing.px.toFloat(), newer.top - older.bottom, 1f)
        }
    }

    /** The hairline beside the video is drawn after (over) the lines: a shaded row reaches that edge and would cover it. */
    @Test
    fun theHairlineStaysOverAShadedRow() {
        compose.setContent { XtraTvTheme { ChatPanel(listOf(shortMessage(1, 1)), ChatStyle(alternateRows = true)) } }
        compose.waitForIdle()
        val hairline = compose.onNodeWithTag("chat-hairline", useUnmergedTree = true).fetchSemanticsNode()
        val siblings = hairline.parent!!.children.map { it.id }
        val lines = compose.onNodeWithTag("chat-lines", useUnmergedTree = true).fetchSemanticsNode().id
        assertTrue("the hairline is drawn after the lines", siblings.indexOf(hairline.id) > siblings.indexOf(lines))
    }

    /** A notice keeps its rounded container `chatX` in from each side of the column. */
    @Test
    fun noticesKeepTheirInset() {
        val notice = ChatLine("n", "", 0, emptyList(), emptyList(), false, ChatEvent.Notice("sabbia gifted 5 subs", null))
        compose.setContent { XtraTvTheme { ChatPanel(listOf(notice), ChatStyle(alternateRows = true)) } }
        compose.waitForIdle()
        val column = bounds("chat-lines")
        val box = bounds("chat-notice")
        assertEquals(32f, box.left - column.left, 0.5f)
        assertEquals(32f, column.right - box.right, 0.5f)
    }

    private val sourPls = Emote("SourPls", "https://cdn.test/SourPls", false, false, EmoteSource.Bttv)
    private val sizedLine = ChatLine("1", "Luna", 0xFFFF4500, listOf("https://cdn.test/mod"), listOf(Part.Text("hello "), Part.EmoteImage(sourPls, emptyList())), false, null)

    /** The font size the line's text is laid out with, in sp: the setting's px, half of it. */
    private fun lineFontSize(): Float {
        val results = mutableListOf<TextLayoutResult>()
        val _ = compose.onNodeWithText("Luna", substring = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single().layoutInput.style.fontSize.value
    }

    private fun emoteHeight() = compose.onNodeWithContentDescription("SourPls").fetchSemanticsNode().boundsInRoot.height
    private fun badgeHeight() = compose.onNodeWithTag("chat-badge", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.height

    /** Only the text size changes (the emote setting stays): the text is laid out at `type.chat(px)` and the badge goes with it. */
    @Test
    fun chatTextFollowsTheTextSizeSetting() {
        var style by mutableStateOf(ChatStyle(textSize = ChatTextSize.Small, emoteSize = EmoteSize.Medium))
        compose.setContent { XtraTvTheme { ChatPanel(listOf(sizedLine), style) } }
        compose.waitForIdle()
        val smallBadge = badgeHeight()
        assertEquals(ChatTextSize.Small.px.pxSp.value, lineFontSize(), 0.01f)
        assertEquals(ChatTextSize.Small.px * 1.1f, smallBadge, 1.5f)
        style = ChatStyle(textSize = ChatTextSize.ExtraLarge, emoteSize = EmoteSize.Medium)
        compose.waitForIdle()
        assertEquals(ChatTextSize.ExtraLarge.px.pxSp.value, lineFontSize(), 0.01f)
        assertEquals(ChatTextSize.ExtraLarge.px * 1.1f, badgeHeight(), 1.5f)
        assertTrue("the badge grows", badgeHeight() > smallBadge + 4f)
    }

    /** Emotes follow their own setting, and stay as they are when only the text size changes. */
    @Test
    fun emotesFollowTheirOwnSetting() {
        var style by mutableStateOf(ChatStyle(textSize = ChatTextSize.Small, emoteSize = EmoteSize.Small))
        compose.setContent { XtraTvTheme { ChatPanel(listOf(sizedLine), style) } }
        compose.waitForIdle()
        assertEquals(EmoteSize.Small.px.toFloat(), emoteHeight(), 1f)
        style = ChatStyle(textSize = ChatTextSize.ExtraLarge, emoteSize = EmoteSize.Small)
        compose.waitForIdle()
        assertEquals("the text size alone does not move the emote", EmoteSize.Small.px.toFloat(), emoteHeight(), 1f)
        style = ChatStyle(textSize = ChatTextSize.ExtraLarge, emoteSize = EmoteSize.Large)
        compose.waitForIdle()
        assertEquals(EmoteSize.Large.px.toFloat(), emoteHeight(), 1f)
    }

    @Test
    fun aWideEmoteTakesTwiceItsHeight() {
        val line = ChatLine("1", "Luna", 0xFFFF4500, emptyList(), listOf(Part.Text("hello "), Part.EmoteImage(sourPls, emptyList(), FfzEffects.WIDE)), false, null)
        compose.setContent { XtraTvTheme { ChatPanel(listOf(line), ChatStyle()) } }
        compose.waitForIdle()
        val bounds = compose.onNodeWithContentDescription("SourPls").fetchSemanticsNode().boundsInRoot
        assertEquals(bounds.height * 2, bounds.width, 1f)
    }

    @Test
    fun aModifierIsNeverDrawnAlone() {
        val ffzX = Emote("ffzX", "https://cdn.test/ffzX", false, false, EmoteSource.Ffz, FfzEffects.HIDDEN or FfzEffects.FLIP_X)
        val line = ChatLine("1", "Luna", 0xFFFF4500, emptyList(), listOf(Part.EmoteImage(ffzX, emptyList()), Part.Text(" hello")), false, null)
        compose.setContent { XtraTvTheme { ChatPanel(listOf(line), ChatStyle()) } }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("ffzX").assertDoesNotExist()
        compose.onNodeWithText("hello", substring = true).assertExists()
    }

    /** The same address drawn still and moving: one answering for the other would stop a new line's emote, or move an old one's. */
    @Test
    fun aStillEmoteHasItsOwnPlaceInTheCache() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val moving = Emote("Dance", "https://cdn.test/dance", animated = true, zeroWidth = false, source = EmoteSource.Bttv)
        assertNotEquals(emoteRequest(context, moving, animate = true).memoryCacheKeyExtras, emoteRequest(context, moving, animate = false).memoryCacheKeyExtras)
        val still = moving.copy(animated = false)
        assertEquals("one picture for both", emoteRequest(context, still, animate = true).memoryCacheKeyExtras, emoteRequest(context, still, animate = false).memoryCacheKeyExtras)
    }

    @Composable
    private fun ChatPanel(lines: List<ChatLine>, style: ChatStyle, modifier: Modifier = Modifier, taken: Dp? = null) =
        ChatPanel({ lines }, style, modifier, taken)
}
