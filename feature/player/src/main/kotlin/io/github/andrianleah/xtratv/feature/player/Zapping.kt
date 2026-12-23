package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.navigation.ZapList

/** Where a live stream's arrows and raids lead, from the [list] it was opened from, as it was then; null from a channel page. */
internal class Zapping(private val list: ZapList?) {
    /** The streams before and after this one in the list: what the arrows lead to. */
    val neighbours: Pair<ZapEntry?, ZapEntry?> = list?.previous() to list?.next()

    /** What the [direction] arrow opens, the list moved to it; null when there is none. */
    fun arrow(direction: ZapDirection): PlayerRoute? {
        val from = list ?: return null
        val neighbour = from.neighbour(direction) ?: return null
        return PlayerRoute(neighbour.login, zap = from.movedTo(neighbour.login).encode(), arrivedFrom = direction.name)
    }

    /**
     * What a raid on [login] opens, as an arrow opens a neighbour: a raided channel that is in the list becomes its
     * current, so the arrows lead on from it; one that is not leaves the list unchanged, its arrows leading where they did
     * from the first stream.
     */
    fun raid(login: String): PlayerRoute {
        val moved = list?.let { from -> if (from.entries.any { it.login == login }) from.movedTo(login) else from }
        return PlayerRoute(login, zap = moved?.encode())
    }
}
