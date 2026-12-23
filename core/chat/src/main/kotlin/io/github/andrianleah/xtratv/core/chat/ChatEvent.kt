package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.twitch.BadgeRef

/** A Twitch emote inside a message, by Unicode code point (as Twitch's `emotes` tag counts). */
data class TwitchEmoteRange(val id: String, val start: Int, val endInclusive: Int)

/** What the chat shows: messages, notices, and removals. */
sealed interface ChatEvent {
    data class Message(
        val id: String,
        val login: String,
        val displayName: String,
        val colorHex: String?,
        val badges: List<BadgeRef>,
        val text: String,
        val twitchEmotes: List<TwitchEmoteRange>,
        val action: Boolean,
        /** When Twitch received it, in epoch milliseconds (`tmi-sent-ts`). */
        val sentAt: Long = 0,
    ) : ChatEvent

    /** A sub, gift, raid or announcement: Twitch's own wording, plus what the user wrote (with its Twitch emotes). */
    data class Notice(
        val systemText: String,
        val userText: String?,
        val twitchEmotes: List<TwitchEmoteRange> = emptyList(),
        val sentAt: Long = 0,
    ) : ChatEvent

    data class Deleted(val messageId: String) : ChatEvent

    data object Cleared : ChatEvent
}
