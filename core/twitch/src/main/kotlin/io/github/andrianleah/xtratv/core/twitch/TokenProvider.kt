package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken

/** Where the signed-in user's token lives. [refreshed] renews it after Twitch rejected it. */
interface TokenProvider {
    suspend fun current(): AuthToken?
    suspend fun refreshed(): AuthToken?
}
