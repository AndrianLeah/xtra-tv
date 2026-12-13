package io.github.andrianleah.xtratv.feature.player.chat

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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChatPanelTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun showsNameMessageAndNotice() {
        val sourPls = Emote("SourPls", "https://cdn.test/SourPls", true, false, EmoteSource.Bttv)
        val lines = listOf(
            ChatLine("1", "Luna", 0xFFFF4500, emptyList(), listOf(Part.Text("hello "), Part.EmoteImage(sourPls, emptyList())), false, null),
            ChatLine("n", "", 0, emptyList(), emptyList(), false, ChatEvent.Notice(NoticeKind.Gift, "sabbia gifted 5 subs", null)),
        )
        compose.setContent { XtraTvTheme { ChatPanel(lines, ChatPosition.Beside) } }

        compose.onNodeWithText("Luna", substring = true).assertExists()
        compose.onNodeWithText("hello", substring = true).assertExists()
        compose.onNodeWithContentDescription("SourPls").assertExists()
        compose.onNodeWithText("sabbia gifted 5 subs").assertExists()
    }
}
