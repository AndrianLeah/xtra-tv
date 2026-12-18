package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.model.toInstantOrNull
import io.github.andrianleah.xtratv.core.twitch.VodComment
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive

/**
 * A past broadcast's chat, replayed in step with the video: every [tickMs] it emits the comments the playhead
 * ([position], ms) has passed, fetching the next page as it runs out. A seek back, or a jump past what is loaded,
 * clears the chat and starts again from the new point. It runs where it is collected, because [position] reads the
 * player, which lives on the main thread; the network calls switch threads inside the client.
 */
class ReplayChatSource(
    private val videoId: String,
    private val comments: VodCommentsSource,
    private val position: () -> Long,
    private val tickMs: Long = 500,
) : ChatEventSource {
    override fun events(channelLogin: String): Flow<ChatEvent> = flow {
        val buffer = ArrayList<VodComment>()
        // Ids already shown, with their offset: only the last seconds are kept, where pages overlap.
        val seen = HashMap<String, Int>()
        var lastSecond = -1L
        var fetchAgainAt = Long.MIN_VALUE

        suspend fun load(from: Int) {
            val page = try {
                comments.comments(videoId, from)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            // A page starts up to ~10 s before [from]: what lies before the ids still remembered was shown already.
            val floor = seen.values.maxOrNull()?.let { it - SEEN_WINDOW_S } ?: Int.MIN_VALUE
            page.filter { it.offsetSeconds >= floor && it.id !in seen && buffer.none { b -> b.id == it.id } }.let { buffer += it }
            buffer.sortBy { it.offsetSeconds }
        }

        while (currentCoroutineContext().isActive) {
            val second = position() / 1000
            val loadedTo = maxOf(buffer.lastOrNull()?.offsetSeconds?.toLong() ?: -1L, lastSecond)
            if (lastSecond >= 0 && (second < lastSecond - 2 || second > loadedTo + 30)) {
                emit(ChatEvent.Cleared)
                buffer.clear()
                seen.clear()
                fetchAgainAt = Long.MIN_VALUE
            }
            if (buffer.isEmpty() && second >= fetchAgainAt) {
                load(maxOf(second, seen.values.maxOrNull()?.toLong() ?: second).toInt())
                if (buffer.isEmpty()) fetchAgainAt = second + 10
            }
            val due = buffer.takeWhile { it.offsetSeconds <= second }
            buffer.subList(0, due.size).clear()
            for (comment in due) {
                if (seen.put(comment.id, comment.offsetSeconds) == null) emit(comment.toMessage())
            }
            val newest = seen.values.maxOrNull() ?: 0
            seen.values.removeAll { it < newest - SEEN_WINDOW_S }
            lastSecond = second
            delay(tickMs)
        }
    }
}

/** How many seconds of shown comment ids are remembered, where pages overlap. */
private const val SEEN_WINDOW_S = 2

/** The comment as a chat message: fragment texts joined, each emote fragment a Twitch emote range in code points. */
fun VodComment.toMessage(): ChatEvent.Message {
    val text = StringBuilder()
    val ranges = mutableListOf<TwitchEmoteRange>()
    var at = 0
    for ((part, emoteId) in fragments) {
        val length = part.codePointCount(0, part.length)
        if (emoteId != null && length > 0) ranges += TwitchEmoteRange(emoteId, at, at + length - 1)
        text.append(part)
        at += length
    }
    val sentAt = createdAt.toInstantOrNull()?.toEpochMilli() ?: 0L
    return ChatEvent.Message(id, login, displayName, color, badges, text.toString(), ranges, action = false, sentAt = sentAt)
}
