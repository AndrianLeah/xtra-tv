package io.github.andrianleah.xtratv.core.chat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/**
 * A channel's last 100 chat lines from recent-messages (robotty/recent-messages2), as Xtra loads them: Twitch's chat
 * sends no history. The service gets the channel's name only, through the plain client: never the account's token.
 * Lines a moderator removed, and the removals themselves, are left out by the service; any failure is no history.
 */
class RecentMessages(
    private val http: OkHttpClient,
    private val baseUrl: HttpUrl = "https://recent-messages.robotty.de/".toHttpUrl(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ChatHistorySource {
    override suspend fun recent(channelLogin: String): List<ChatEvent> {
        val url = baseUrl.newBuilder()
            .addPathSegments("api/v2/recent-messages")
            .addPathSegment(channelLogin)
            .addQueryParameter("limit", "100")
            .addQueryParameter("hide_moderated_messages", "true")
            .addQueryParameter("hide_moderation_messages", "true")
            .build()
        return try {
            val text = http.getText(url.toString()) ?: return emptyList()
            // The caller is the screen's thread: a hundred lines of JSON and IRC are decoded off it.
            withContext(io) {
                emoteJson.decodeFromString<Answer>(text).messages
                    .mapNotNull { raw -> IrcParser.parse(raw)?.let(IrcParser::event) }
                    .filter { it is ChatEvent.Message || it is ChatEvent.Notice }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** `{"messages": [raw IRC lines], "error": …, "error_code": …}`: a channel it had not joined yet has few or none. */
    @Serializable private class Answer(val messages: List<String> = emptyList())
}
