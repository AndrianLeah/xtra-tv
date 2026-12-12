package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken

sealed interface PollResult {
    /** The user has not confirmed the code yet: poll again after the interval. */
    data object Pending : PollResult

    /** Polling too often: add 5 seconds to the interval. */
    data object SlowDown : PollResult

    data object Expired : PollResult

    data object Denied : PollResult

    data class Success(val token: AuthToken) : PollResult
}
