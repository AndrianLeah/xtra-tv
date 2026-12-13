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
    /** Who wrote it (empty for notices), for hiding bots. */
    val login: String = "",
    /** When Twitch received it, in epoch milliseconds. */
    val sentAt: Long = 0,
    /** Removed by a moderator: kept so the chat can show "message deleted", or hide it. */
    val deleted: Boolean = false,
    /** Counts lines from the first, so alternating row colours stay with their line as new ones arrive. */
    val seq: Long = 0,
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
    private var seq = 0L
    @Volatile private var sources = AllEmoteSources

    // The lines on screen and the events behind them, so switching an emote service rebuilds what is shown.
    private var current = emptyList<ChatLine>()
    private val events = HashMap<String, ChatEvent>()

    fun open(channelLogin: String, channelId: String) {
        close()
        emotes = Emotes.None
        badgeUrls = emptyMap()
        current = emptyList()
        events.clear()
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
            source.events(channelLogin).collect { event ->
                pending.addLast(event)
                if (flushScheduled) return@collect
                flushScheduled = true
                launch {
                    delay(flushMs)
                    flushScheduled = false
                    var next = current
                    while (pending.isNotEmpty()) {
                        next = apply(next, pending.removeFirst())
                        if (next.size > maxLines * 2) next = next.takeLast(maxLines)
                    }
                    current = next.takeLast(maxLines)
                    val kept = current.mapTo(HashSet()) { it.id }
                    events.keys.retainAll(kept)
                    _lines.value = current
                }
            }
        }
    }

    /**
     * Shows emotes from [sources] only ([EmoteSource.Twitch] included, or Twitch's own stay text too); the lines
     * already on screen are rebuilt, so a service switched off falls back to the next one that has the name.
     */
    fun setEmoteSources(sources: Set<EmoteSource>) {
        if (sources == this.sources) return
        this.sources = sources
        scope.launch {
            current = current.map { line ->
                when (val event = events[line.id]) {
                    is ChatEvent.Message -> line.copy(parts = buildParts(event, emotes, sources))
                    is ChatEvent.Notice -> line.copy(parts = noticeParts(event))
                    else -> line
                }
            }
            _lines.value = current
        }
    }

    private fun apply(lines: List<ChatLine>, event: ChatEvent): List<ChatLine> = when (event) {
        // A message already on screen is not added again: the list keys lines by id.
        is ChatEvent.Message -> if (events.containsKey(event.id)) lines else {
            events[event.id] = event
            lines + line(event)
        }
        is ChatEvent.Notice -> {
            val id = "notice-${notices++}"
            events[id] = event
            lines + ChatLine(id, "", 0, emptyList(), noticeParts(event), false, event, sentAt = event.sentAt, seq = seq++)
        }
        is ChatEvent.Deleted -> lines.map { if (it.id == event.messageId) it.copy(deleted = true) else it }
        ChatEvent.Cleared -> {
            events.clear()
            emptyList()
        }
    }

    private fun noticeParts(notice: ChatEvent.Notice) = notice.userText?.let { buildParts(it, notice.twitchEmotes, emotes, sources) }.orEmpty()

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
        parts = buildParts(message, emotes, sources),
        action = message.action,
        notice = null,
        login = message.login,
        sentAt = message.sentAt,
        seq = seq++,
    )
}
