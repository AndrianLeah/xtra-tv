package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken

/** Where the signed-in user's token lives. */
interface TokenProvider {
    suspend fun current(): AuthToken?

    /**
     * The token to use instead of [refused], which Twitch rejected: a new one, or the one stored since [refused] was sent.
     * Null when there is none (signed out, or the renewal failed).
     */
    suspend fun refreshed(refused: AuthToken): AuthToken?
}

/** A [TokenProvider] that also keeps the token: sign-in saves it, sign-out clears it. */
interface TokenStore : TokenProvider {
    suspend fun save(token: AuthToken)
    suspend fun clear()
    fun signedIn(): Boolean
}
