package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.twitch.TokenStore

/** Each person's own sign-in: one store per person, the same one on every call. */
interface PersonTokens {
    fun of(personId: String): TokenStore
    fun delete(personId: String)
}
