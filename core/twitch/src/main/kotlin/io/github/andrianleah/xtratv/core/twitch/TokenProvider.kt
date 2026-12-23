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

/** Whether whoever is watching is signed in: all a screen needs to know. */
fun interface SignedIn {
    fun signedIn(): Boolean
}

/** A [TokenProvider] that also keeps the token a sign-in gives. */
interface TokenStore : TokenProvider, SignedIn {
    suspend fun save(token: AuthToken)
}
