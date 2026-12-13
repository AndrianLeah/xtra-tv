package io.github.andrianleah.xtratv.core.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IrcParserTest {
    private fun event(line: String) = IrcParser.parse(line)?.let(IrcParser::event)

    @Test
    fun parsesPrivmsgWithTags() {
        val msg = event(
            "@badges=subscriber/12,premium/1;color=#FF4500;display-name=Luna;emotes=;id=abc-1 " +
                ":luna!luna@luna.tmi.twitch.tv PRIVMSG #strogo :that jump was clean",
        ) as ChatEvent.Message

        assertEquals("abc-1", msg.id)
        assertEquals("luna", msg.login)
        assertEquals("Luna", msg.displayName)
        assertEquals("#FF4500", msg.colorHex)
        assertEquals(listOf("subscriber" to "12", "premium" to "1"), msg.badges)
        assertEquals("that jump was clean", msg.text)
        assertEquals(false, msg.action)
    }

    @Test
    fun unescapesTagValues() {
        val notice = event(
            "@msg-id=sub;system-msg=Luna\\ssubscribed\\swith\\:Prime.\\r\\n;display-name=Luna :tmi.twitch.tv USERNOTICE #strogo",
        ) as ChatEvent.Notice

        assertEquals("Luna subscribed with;Prime.", notice.systemText)
    }

    @Test
    fun emoteRangesCountCodePoints() {
        val text = "\uD83D\uDE00 Kappa hi"
        val msg = event("@emotes=25:2-6;id=x :u!u@u PRIVMSG #c :$text") as ChatEvent.Message

        val range = msg.twitchEmotes.single()
        assertEquals(TwitchEmoteRange("25", 2, 6), range)
        val codePoints = text.codePoints().toArray()
        assertEquals("Kappa", String(codePoints, range.start, range.endInclusive - range.start + 1))
    }

    @Test
    fun actionMessage() {
        val msg = event("@id=x :u!u@u PRIVMSG #c :\u0001ACTION waves\u0001") as ChatEvent.Message
        assertEquals(true, msg.action)
        assertEquals("waves", msg.text)
    }

    @Test
    fun usernoticeKinds() {
        fun kind(id: String) = (event("@msg-id=$id;system-msg=x :tmi.twitch.tv USERNOTICE #c") as ChatEvent.Notice).kind
        assertEquals(NoticeKind.Sub, kind("sub"))
        assertEquals(NoticeKind.Resub, kind("resub"))
        assertEquals(NoticeKind.Gift, kind("subgift"))
        assertEquals(NoticeKind.Gift, kind("submysterygift"))
        assertEquals(NoticeKind.Raid, kind("raid"))
        assertEquals(NoticeKind.Announcement, kind("announcement"))
        assertEquals(NoticeKind.Other, kind("bitsbadgetier"))
        val withText = event("@msg-id=resub;system-msg=Luna\\ssubscribed :tmi.twitch.tv USERNOTICE #c :love the stream") as ChatEvent.Notice
        assertEquals("love the stream", withText.userText)
    }

    @Test
    fun usernoticeKeepsTheEmotesOfItsText() {
        val notice = event("@msg-id=resub;emotes=25:5-9;system-msg=x :tmi.twitch.tv USERNOTICE #c :love Kappa") as ChatEvent.Notice
        assertEquals(listOf(TwitchEmoteRange("25", 5, 9)), notice.twitchEmotes)
    }

    @Test
    fun readsTheSendTime() {
        val message = event("@tmi-sent-ts=1734100000000;id=1 :luna!luna@luna.tmi.twitch.tv PRIVMSG #c :hi") as ChatEvent.Message
        assertEquals(1734100000000, message.sentAt)
    }

    @Test
    fun clearmsgAndClearchat() {
        assertEquals(ChatEvent.Deleted("abc"), event("@target-msg-id=abc :tmi.twitch.tv CLEARMSG #c :bad words"))
        assertEquals(ChatEvent.Cleared, event(":tmi.twitch.tv CLEARCHAT #c"))
        assertNull(event("@ban-duration=600 :tmi.twitch.tv CLEARCHAT #c :someone"))
    }
}
