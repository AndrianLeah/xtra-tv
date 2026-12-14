package io.github.andrianleah.xtratv.shell

import io.github.andrianleah.xtratv.core.accounts.startsAgain

/**
 * How long the app was away (the TV slept, or Home and back later): [started] is true when that counts as a new start,
 * at least half an hour (Plan 8). [now] is a clock that keeps running while the TV sleeps.
 */
class AwayClock(private val now: () -> Long) {
    private var stoppedAt: Long? = null

    fun stopped() {
        stoppedAt = now()
    }

    fun started(): Boolean {
        val at = stoppedAt ?: return false
        stoppedAt = null
        return startsAgain(now() - at)
    }
}
