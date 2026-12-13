package io.github.andrianleah.xtratv.feature.player.chat

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.chat.ChatEvent
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.Emote
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.chat.NoticeKind
import io.github.andrianleah.xtratv.core.chat.Part
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import java.time.Instant
import java.util.TimeZone
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
        val notice = ChatLine("n", "", 0, emptyList(), emptyList(), false, ChatEvent.Notice(NoticeKind.Gift, "sabbia gifted 5 subs", null))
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
            ChatLine("n", "", 0, emptyList(), emptyList(), false, ChatEvent.Notice(NoticeKind.Gift, "sabbia gifted 5 subs", null)),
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
        val notice = ChatEvent.Notice(NoticeKind.Announcement, "", "check it out dinkFR")
        val lines = listOf(ChatLine("n", "", 0, emptyList(), listOf(Part.Text("check it out "), Part.EmoteImage(dink, emptyList())), false, notice))
        compose.setContent { XtraTvTheme { ChatPanel(lines, ChatStyle()) } }

        compose.onNodeWithContentDescription("dinkFR").assertExists()
    }
}
