package io.github.andrianleah.xtratv.feature.player.vod

import kotlinx.coroutines.CancellationException

/** What [block] gives, or null when it fails; a cancellation still cancels. */
internal suspend fun <T> quietly(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
