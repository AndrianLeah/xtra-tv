package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TokenStore

/** The app's [TokenStore]: whoever is watching now. With nobody, signed out, and nothing is saved. */
class CurrentTokens(private val people: People, private val tokens: PersonTokens) : TokenStore {
    private fun store(): TokenStore? = people.current.value?.let { tokens.of(it.id) }

    override suspend fun current(): AuthToken? = store()?.current()
    override suspend fun refreshed(): AuthToken? = store()?.refreshed()
    override suspend fun save(token: AuthToken) { store()?.save(token) }
    override suspend fun clear() { store()?.clear() }
    override fun signedIn(): Boolean = store()?.signedIn() == true
}
