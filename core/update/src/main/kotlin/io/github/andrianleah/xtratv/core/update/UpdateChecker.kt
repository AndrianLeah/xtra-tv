package io.github.andrianleah.xtratv.core.update

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface CheckStatus {
    data object NotChecked : CheckStatus
    data object Checking : CheckStatus
    data class UpToDate(val at: Long) : CheckStatus
    data class Available(val release: Release, val at: Long) : CheckStatus
    data class Failed(val at: Long) : CheckStatus
}

/**
 * Asks GitHub whether a newer release exists, for the launch check and for Settings → About alike. A failure is a
 * status, never an exception; a check asked while one runs waits for that one. "Later" holds for this run only.
 */
class UpdateChecker(
    private val source: ReleaseSource,
    private val installed: InstalledVersion,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val _status = MutableStateFlow<CheckStatus>(CheckStatus.NotChecked)
    val status: StateFlow<CheckStatus> = _status.asStateFlow()

    private val lock = Mutex()
    private var running: CompletableDeferred<CheckStatus>? = null
    private val dismissed = mutableSetOf<Version>()

    suspend fun check(): CheckStatus {
        val (mine, result) = lock.withLock {
            running?.let { false to it } ?: (true to CompletableDeferred<CheckStatus>().also { running = it })
        }
        if (!mine) return result.await()
        val before = _status.value
        _status.value = CheckStatus.Checking
        val status = try {
            val latest = source.latest()
            if (latest != null && latest.version > installed.get()) CheckStatus.Available(latest, clock()) else CheckStatus.UpToDate(clock())
        } catch (e: CancellationException) {
            lock.withLock { running = null }
            result.cancel()
            // A check that stops (its screen went) leaves what was known before it.
            _status.value = before
            throw e
        } catch (e: Exception) {
            CheckStatus.Failed(clock())
        }
        _status.value = status
        lock.withLock { running = null }
        result.complete(status)
        return status
    }

    /** "Later": [version] is not offered again until the app starts anew. */
    fun dismiss(version: Version) {
        dismissed += version
    }

    /** The release to offer: a newer one found, and not put off with "Later". */
    fun offered(): Release? = (_status.value as? CheckStatus.Available)?.release?.takeIf { it.version !in dismissed }
}
