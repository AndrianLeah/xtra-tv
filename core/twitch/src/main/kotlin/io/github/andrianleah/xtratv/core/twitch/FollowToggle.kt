package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.FollowPhase
import io.github.andrianleah.xtratv.core.model.FollowStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface FollowState {
    data object Hidden : FollowState

    /** [id]: the channel's, or the category's. */
    data class Shown(val id: String, val followed: Boolean, val phase: FollowPhase = FollowPhase.Settled) : FollowState
}

/** What a press on the follow button does, on a channel page and in the player. */
enum class FollowPress { Follow, Ask, Retry, Ignore }

/**
 * Ignored while Twitch answers (a quick second press never asks to unfollow); a failed one retries without asking; a
 * followed one asks before it unfollows; else it follows.
 */
fun FollowState.Shown.pressed(): FollowPress = when (phase) {
    FollowPhase.Working -> FollowPress.Ignore
    FollowPhase.Failed -> FollowPress.Retry
    FollowPhase.Settled -> if (followed) FollowPress.Ask else FollowPress.Follow
}

/**
 * Does what [pressed] says, on a channel page, a category's and in the player: [onFollow], [onAsk] (the question before
 * an unfollow) or [onRetry]; nothing while Twitch answers.
 */
fun FollowState.Shown.press(onFollow: () -> Unit, onAsk: () -> Unit, onRetry: () -> Unit) {
    when (pressed()) {
        FollowPress.Follow -> onFollow()
        FollowPress.Ask -> onAsk()
        FollowPress.Retry -> onRetry()
        FollowPress.Ignore -> Unit
    }
}

/**
 * The follow button of one channel: hidden until Twitch says whether the signed-in person follows it, then
 * shown at once as the person's press wants it, and back to what Twitch has when Twitch refuses. [scope] is the
 * screen's; a press's request runs in [requests], the application's, so it finishes even when the screen goes.
 */
class FollowToggle(
    private val source: FollowSource,
    private val scope: CoroutineScope,
    private val requests: CoroutineScope,
    private val failedForMs: Long = 5_000,
    private val pending: PendingFollows? = null,
) {
    /** What [load] and [refresh] were last asked for: the name an unfollow is told to [pending] by. */
    private var asked: String? = null

    private val mutable = MutableStateFlow<FollowState>(FollowState.Hidden)
    val state: StateFlow<FollowState> = mutable.asStateFlow()
    private var job: Job? = null

    fun load(name: String) {
        asked = name
        job?.cancel()
        mutable.value = FollowState.Hidden
        job = scope.launch {
            val status = status(name)
            mutable.value = if (status == null || status.own) {
                FollowState.Hidden
            } else {
                FollowState.Shown(status.id, status.followed)
            }
        }
    }

    /**
     * Asks Twitch again, quietly, when the screen shows again (the follow may have changed on another screen) or after a
     * "Try again": a shown button stays shown and takes the answer, a hidden one shows when the answer allows it. No answer,
     * or the person's own channel, keeps what shows. Nothing while Twitch is already asked or answers a press, or while a
     * failure shows.
     */
    fun refresh(name: String) {
        asked = name
        val now = mutable.value
        if (job?.isActive == true || now is FollowState.Shown && now.phase != FollowPhase.Settled) return
        job = scope.launch {
            val status = status(name)
            if (status == null || status.own) return@launch
            mutable.value = when (val shown = mutable.value) {
                is FollowState.Shown -> shown.copy(followed = status.followed)
                FollowState.Hidden -> FollowState.Shown(status.id, status.followed)
            }
        }
    }

    /** What Twitch says of [name], or null when it does not answer. */
    private suspend fun status(name: String): FollowStatus? = try {
        source.followStatus(name)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    fun follow() = change(to = true)

    fun unfollow() = change(to = false)

    /** Repeats what failed, without asking again. */
    fun retry() {
        val shown = mutable.value as? FollowState.Shown ?: return
        if (shown.phase == FollowPhase.Failed) change(to = !shown.followed)
    }

    private fun change(to: Boolean) {
        val shown = mutable.value as? FollowState.Shown ?: return
        if (shown.phase == FollowPhase.Working || shown.followed == to) return
        job?.cancel()
        mutable.value = shown.copy(followed = to, phase = FollowPhase.Working)
        val unfollowing = if (to) null else asked?.let { pending?.start(it) }
        // The request runs in the application's scope: the screen going (Back at once after the heart) does not cancel it,
        // and an unfollow stays pending until Twitch has answered, not until the failure has been shown; a follow only tells its end.
        val request = requests.async {
            try {
                if (to) source.follow(shown.id) else source.unfollow(shown.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
        if (to) pending?.let { request.invokeOnCompletion { _ -> it.followEnded() } }
        unfollowing?.let { request.invokeOnCompletion { _ -> it.finish() } }
        job = scope.launch {
            if (request.await()) {
                mutable.value = shown.copy(followed = to, phase = FollowPhase.Settled)
            } else {
                mutable.value = shown.copy(followed = !to, phase = FollowPhase.Failed)
                delay(failedForMs)
                mutable.value = shown.copy(followed = !to, phase = FollowPhase.Settled)
            }
        }
    }
}
