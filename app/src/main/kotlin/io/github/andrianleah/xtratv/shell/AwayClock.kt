package io.github.andrianleah.xtratv.shell

import io.github.andrianleah.xtratv.core.accounts.startsAgain

/**
 * When the app starts anew, so the start rule runs (Plan 8): in a new process, and after half an hour away (the TV slept,
 * or Home and back later). One for the whole process: Android may make the activity again at any moment. [now] is a clock
 * that keeps running while the TV sleeps.
 */
class AwayClock(private val now: () -> Long) {
    private var stoppedAt: Long? = null
    private var shown = false

    /**
     * What of [saved], the screens as Android kept them, a new activity gets: all when it was here a moment ago (the TV's
     * language changed), nothing at a new start. After the process was killed it would open the last person's screen.
     */
    fun <T> kept(saved: T?): T? {
        val again = !shown || started()
        shown = true
        return saved.takeUnless { again }
    }

    fun stopped() {
        stoppedAt = now()
    }

    fun started(): Boolean {
        val at = stoppedAt ?: return false
        stoppedAt = null
        return startsAgain(now() - at)
    }
}
