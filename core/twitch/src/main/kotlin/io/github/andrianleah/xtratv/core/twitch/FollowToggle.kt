package io.github.andrianleah.xtratv.core.twitch

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface FollowState {
    data object Hidden : FollowState

    data class Shown(
        val channelId: String,
        val followed: Boolean,
        val working: Boolean = false,
        val failed: Boolean = false,
    ) : FollowState
}

/**
 * The follow button of one channel: hidden until Twitch says whether the signed-in person follows it, then
 * shown at once as the person's press wants it, and back to what Twitch has when Twitch refuses.
 */
class FollowToggle(
    private val source: FollowSource,
    private val scope: CoroutineScope,
    private val failedForMs: Long = 5_000,
) {
    private val mutable = MutableStateFlow<FollowState>(FollowState.Hidden)
    val state: StateFlow<FollowState> = mutable.asStateFlow()
    private var job: Job? = null

    fun load(login: String) {
        job?.cancel()
        mutable.value = FollowState.Hidden
        job = scope.launch {
            val status = try {
                source.followStatus(login)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            mutable.value = if (status == null || status.own) {
                FollowState.Hidden
            } else {
                FollowState.Shown(status.channelId, status.followed)
            }
        }
    }

    fun follow() = change(to = true)

    fun unfollow() = change(to = false)

    /** Repeats what failed, without asking again. */
    fun retry() {
        val shown = mutable.value as? FollowState.Shown ?: return
        if (shown.failed) change(to = !shown.followed)
    }

    private fun change(to: Boolean) {
        val shown = mutable.value as? FollowState.Shown ?: return
        if (shown.working || shown.followed == to) return
        job?.cancel()
        mutable.value = shown.copy(followed = to, working = true, failed = false)
        job = scope.launch {
            val accepted = try {
                if (to) source.follow(shown.channelId) else source.unfollow(shown.channelId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (accepted) {
                mutable.value = shown.copy(followed = to)
            } else {
                mutable.value = shown.copy(followed = !to, failed = true)
                delay(failedForMs)
                mutable.value = shown.copy(followed = !to)
            }
        }
    }
}
