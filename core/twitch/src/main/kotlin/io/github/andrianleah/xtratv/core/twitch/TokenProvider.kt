package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken

/** Where the signed-in user's token lives. [refreshed] renews it after Twitch rejected it. */
interface TokenProvider {
    suspend fun current(): AuthToken?
    suspend fun refreshed(): AuthToken?
}

/** A [TokenProvider] that also keeps the token: sign-in saves it, sign-out clears it. */
interface TokenStore : TokenProvider {
    suspend fun save(token: AuthToken)
    suspend fun clear()
    fun signedIn(): Boolean
}
