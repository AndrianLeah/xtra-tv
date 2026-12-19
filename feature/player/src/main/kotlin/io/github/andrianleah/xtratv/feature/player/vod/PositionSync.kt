package io.github.andrianleah.xtratv.feature.player.vod

import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.twitch.TwitchPosition
import io.github.andrianleah.xtratv.core.twitch.ViewingHistorySource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Where a past broadcast was left, kept on the TV and on Twitch: opening takes the newer of the two, and every save goes
 * to both. Twitch hears only about the signed-in person who opened the video: another person chosen since gets nothing
 * written on Twitch (the token would be theirs, the history the first one's). Signed out, or Twitch failing or slower
 * than [TWITCH_WAIT_MS]: the TV's alone, and nothing shows. The same second twice is saved once. One per video screen.
 */
class PositionSync @Inject constructor(
    private val local: ResumePositions,
    private val twitch: ViewingHistorySource,
    private val people: People,
) {
    /** The Twitch account of whoever opened the video; null when nobody signed in did. */
    private var openedBy: String? = null

    /** The video and the second last saved: paused (or buffering, or stopped while paused), nothing new to save. */
    private var lastSaved: Pair<String, Long>? = null

    /** The newer of the TV's position and Twitch's, either alone when the other is missing or fails; null when neither. */
    suspend fun open(videoId: String): Long? {
        val user = signedIn().also { openedBy = it }
        val mine = quietly { local.entry(videoId) }
        val theirs = if (user == null) null else twitchPosition(videoId)
        return when {
            theirs == null -> mine?.ms
            mine == null || theirs.updatedAtMs > mine.savedAtMs -> theirs.ms
            else -> mine.ms
        }
    }

    /**
     * Saves [ms] of a [lengthMs] video on the TV, then on Twitch in seconds while the one who opened it still watches;
     * nothing when it is the second saved last, so a paused video's time stays the time it was left.
     */
    suspend fun save(videoId: String, ms: Long, lengthMs: Long) {
        val seconds = ms / 1_000
        val saving = videoId to seconds
        if (saving == lastSaved) return
        lastSaved = saving
        quietly { local.set(videoId, ms, lengthMs) }
        val user = openedBy ?: return
        if (signedIn() != user) return
        val _ = quietly { twitch.save(user, videoId, seconds.toInt()) }
    }

    /**
     * Twitch's answer, waited for [TWITCH_WAIT_MS] at most. OkHttp's call blocks its thread and cancelling does not stop
     * it, so the request runs on a job of its own: on time out the opening goes on and the late answer is dropped.
     */
    private suspend fun twitchPosition(videoId: String): TwitchPosition? {
        val answer = CoroutineScope(currentCoroutineContext() + Job()).async { quietly { twitch.position(videoId) } }
        return try {
            withTimeoutOrNull(TWITCH_WAIT_MS) { answer.await() }
        } finally {
            answer.cancel()
        }
    }

    private fun signedIn(): String? = people.current.value?.takeUnless { it.needsSignIn }?.twitchId

    private suspend fun <T> quietly(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val TWITCH_WAIT_MS = 2_000L
    }
}
