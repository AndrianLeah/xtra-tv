package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The unfollows Twitch has not answered yet, by name, for a list that loads meanwhile (Browse's Followed, when Back races
 * the unfollow on a category's page): it may still carry what the unfollow removes. One for the app; a screen starts an
 * unfollow with [unfollowing], and calls [Pending.finish] when Twitch has answered or the request is dropped.
 */
class PendingFollows {
    private val names = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val finished = MutableStateFlow(0)

    /** The names being unfollowed now. */
    fun unfollowing(): Set<String> = names.value.keys

    /** Counts up each time an unfollow ends, however it ended: a list that answered before it asks again. */
    val settled: StateFlow<Int> = finished.asStateFlow()

    /** [name] starts to be unfollowed. */
    fun unfollowing(name: String): Pending {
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
