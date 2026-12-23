package io.github.andrianleah.xtratv.core.navigation

import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Which way an arrow leads in a [ZapList]. */
enum class ZapDirection { Previous, Next }

/** One stream of a [ZapList]: what an arrow shows, and what a neighbour says under its name ([category], [viewers] as they were). */
@Serializable
data class ZapEntry(val login: String, val displayName: String, val avatarUrl: String?, val category: String? = null, val viewers: Int? = null)

/**
 * The list a stream was opened from (Following, Browse → Live, a category), as it was then: the player's arrows lead
 * to the stream before and after [current]. Carried in [PlayerRoute.zap] as text.
 */
@Serializable
data class ZapList(val entries: List<ZapEntry>, val current: String) {
    private val index: Int get() = entries.indexOfFirst { it.login == current }

    fun previous(): ZapEntry? = index.takeIf { it > 0 }?.let { entries[it - 1] }

    fun next(): ZapEntry? = index.takeIf { it >= 0 }?.let { entries.getOrNull(it + 1) }

    fun neighbour(direction: ZapDirection): ZapEntry? = if (direction == ZapDirection.Previous) previous() else next()

    fun movedTo(login: String): ZapList = copy(current = login)

    fun encode(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun decode(text: String?): ZapList? = text?.let { quietly { json.decodeFromString(serializer(), it) } }

        /** Streams kept on each side of the opened one: a long scroll must not grow the player's saved state without end. */
        const val KEPT_EACH_SIDE = 50

        fun of(streams: List<LiveStream>, opened: String): ZapList {
            val at = streams.indexOfFirst { it.login == opened }
            val kept = if (at < 0) streams else streams.subList((at - KEPT_EACH_SIDE).coerceAtLeast(0), (at + KEPT_EACH_SIDE + 1).coerceAtMost(streams.size))
            return ZapList(kept.map { ZapEntry(it.login, it.displayName, it.avatarUrl, it.category, it.viewers) }, opened)
        }
    }
}

/** The player on [stream], with the [list] it is opened from for its arrows. */
fun playerRoute(stream: LiveStream, list: List<LiveStream>): PlayerRoute = PlayerRoute(stream.login, zap = ZapList.of(list, stream.login).encode())
