package io.github.andrianleah.xtratv.core.chat

import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * apply as soon as they have loaded. [scope] must run on one thread (the screen's): batching state is not locked.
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
            // Batches without a running timer: the first event of a burst schedules one flush [flushMs] later,
            // so an idle chat costs nothing (no wake-ups on the TV) and a busy one updates the screen ~7 times a second.
            val pending = ArrayDeque<ChatEvent>()
            var flushScheduled = false
            var lines = emptyList<ChatLine>()
            source.events(channelLogin).collect { event ->
                pending.addLast(event)
                if (flushScheduled) return@collect
                flushScheduled = true
                launch {
                    delay(flushMs)
                    flushScheduled = false
                    var next = lines
                    while (pending.isNotEmpty()) {
                        next = apply(next, pending.removeFirst())
                        if (next.size > maxLines * 2) next = next.takeLast(maxLines)
                    }
                    lines = next.takeLast(maxLines)
                    _lines.value = lines
                }
            }
        }
    }

    private fun apply(lines: List<ChatLine>, event: ChatEvent): List<ChatLine> = when (event) {
        is ChatEvent.Message -> lines + line(event)
        is ChatEvent.Notice -> lines + ChatLine("notice-${notices++}", "", 0, emptyList(),
            event.userText?.let { buildParts(it, event.twitchEmotes, emotes) }.orEmpty(), false, event)
        is ChatEvent.Deleted -> lines.filterNot { it.id == event.messageId }
        ChatEvent.Cleared -> emptyList()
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
