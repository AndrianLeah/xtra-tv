package io.github.andrianleah.xtratv.core.model

import kotlin.coroutines.cancellation.CancellationException

/**
 * What [block] gives, or null when it fails; a cancellation still cancels. Instead of `runCatching`, which would keep a
 * cancelled coroutine going and hide a crash of the program's own (`FailuresTest`).
 */
inline fun <T> quietly(block: () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
