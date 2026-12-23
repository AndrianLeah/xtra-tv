package io.github.andrianleah.xtratv.feature.player.shared

import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.coroutines.delay

/**
 * What [ask] gives, once it gives something: a failure and null are no answer, and it is asked again after [firstWaitMs],
 * then after twice as long each time, up to [maxWaitMs]. It ends with the coroutine, not by itself.
 */
internal suspend fun <T : Any> untilAnswered(firstWaitMs: Long = 5_000, maxWaitMs: Long = 120_000, ask: suspend () -> T?): T {
    var wait = firstWaitMs
    while (true) {
        quietly { ask() }?.let { return it }
        delay(wait)
        wait = (wait * 2).coerceAtMost(maxWaitMs)
    }
}
