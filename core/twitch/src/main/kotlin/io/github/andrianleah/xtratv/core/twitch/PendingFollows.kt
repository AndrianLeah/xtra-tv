package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Qualifier

/**
 * The unfollows Twitch has not answered yet, by name, for a list that loads meanwhile (Browse's Followed, when Back races
 * the unfollow on a category's page; Following, after a channel's): it may still carry what the unfollow removes. The app
 * has two, one for the categories, by name, and one for the channels, by login ([ChannelFollows]); a screen starts an
 * unfollow with [start], and calls [Pending.finish] when Twitch has answered or the request is dropped. A follow is not
 * kept (a list may only miss it), but its end is told with [followEnded], so the list asks again.
 */
class PendingFollows {
    private val names = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val finished = MutableStateFlow(0)

    /** The names being unfollowed now. */
    fun names(): Set<String> = names.value.keys

    /** Counts up each time an unfollow or a follow ends, however it ended: a list that answered before it asks again. */
    val settled: StateFlow<Int> = finished.asStateFlow()

    /** A follow ended, however it ended: a list that answered before it asks again. */
    fun followEnded() = finished.update { it + 1 }

    /** [name] starts to be unfollowed. */
    fun start(name: String): Pending {
        names.update { it + (name to (it[name] ?: 0) + 1) }
        return Pending(name)
    }

    inner class Pending internal constructor(private val name: String) {
        private var done = false

        /** The unfollow ended; a second call does nothing. */
        fun finish() {
            if (done) return
            done = true
            names.update { map -> (map[name] ?: 0).let { n -> if (n <= 1) map - name else map + (name to n - 1) } }
            finished.update { it + 1 }
        }
    }
}

/** The channels' [PendingFollows], by login; without it, the categories'. */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ChannelFollows
