package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Where chat events come from: [ChatConnection] in the app, a fake in tests. */
fun interface ChatEventSource {
    fun events(channelLogin: String): Flow<ChatEvent>
}

/** One line on screen: a message ([notice] null) or a sub, gift, raid or announcement notice. */
data class ChatLine(
    val id: String,
    val name: String,
    val nameColor: Long,
    val badges: List<String>,
    val parts: List<Part>,
    val action: Boolean,
    val notice: ChatEvent.Notice?,
)

/**
 * A channel's chat as lines ready to draw. Events are applied in batches every [flushMs] (one screen update for a
 * burst), and at most [maxLines] are kept. Chat starts at once with Twitch emotes; third-party emotes and badges
 * apply as soon as they have loaded.
 */
class ChatSession(
    private val source: ChatEventSource,
    private val catalog: EmoteCatalog,
    private val badges: BadgeSource,
    private val scope: CoroutineScope,
    private val flushMs: Long = 150,
    private val maxLines: Int = 150,
) {
    private val _lines = MutableStateFlow<List<ChatLine>>(emptyList())
    val lines: StateFlow<List<ChatLine>> = _lines.asStateFlow()

    @Volatile private var emotes = Emotes.None
    @Volatile private var badgeUrls = emptyMap<String, String>()
    private var job: Job? = null
    private var notices = 0

    fun open(channelLogin: String, channelId: String) {
        close()
        emotes = Emotes.None
        badgeUrls = emptyMap()
        job = scope.launch {
            launch { emotes = catalog.load(channelId) }
            launch {
                badgeUrls = try {
                    badges.badges(channelLogin).associate { "${it.setId}/${it.version}" to it.imageUrl }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emptyMap()
                }
            }
            val pending = Channel<ChatEvent>(Channel.UNLIMITED)
            launch { source.events(channelLogin).collect { pending.send(it) } }
            var lines = emptyList<ChatLine>()
            while (isActive) {
                delay(flushMs)
                var next = lines
                var changed = false
                while (true) {
                    val event = pending.tryReceive().getOrNull() ?: break
                    changed = true
                    next = when (event) {
                        is ChatEvent.Message -> next + line(event)
                        is ChatEvent.Notice -> next + ChatLine("notice-${notices++}", "", 0, emptyList(),
                            event.userText?.let { listOf(Part.Text(it)) }.orEmpty(), false, event)
                        is ChatEvent.Deleted -> next.filterNot { it.id == event.messageId }
                        ChatEvent.Cleared -> emptyList()
                    }
                    if (next.size > maxLines * 2) next = next.takeLast(maxLines)
                }
                if (changed) {
                    lines = next.takeLast(maxLines)
                    _lines.value = lines
                }
            }
        }
    }

    fun close() {
        job?.cancel()
        job = null
        _lines.value = emptyList()
    }

    private fun line(message: ChatEvent.Message) = ChatLine(
        id = message.id,
        name = message.displayName,
        nameColor = readableNameColor(message.colorHex, message.login),
        badges = message.badges.mapNotNull { (set, version) -> badgeUrls["$set/$version"] },
        parts = buildParts(message, emotes),
        action = message.action,
        notice = null,
    )
}
