package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import java.util.concurrent.ConcurrentHashMap

/** The app's [TokenStore]: whoever is watching now. With nobody, signed out, and nothing is saved. */
class CurrentTokens(private val people: People, private val tokens: PersonTokens) : TokenStore {
    /**
     * Whose each token handed out is, by person. A request can outlive a change of person (an unfollow ends in the app's
     * scope): its refused token is renewed as theirs, never swapped for the one of whoever is watching since.
     */
    private val owners = ConcurrentHashMap<String, String>()

    private fun store(): TokenStore? = people.current.value?.let { tokens.of(it.id) }

    override suspend fun current(): AuthToken? {
        val id = people.current.value?.id ?: return null
        return tokens.of(id).current()?.also { owners[it.accessToken] = id }
    }

    override suspend fun refreshed(refused: AuthToken): AuthToken? {
        val id = owners[refused.accessToken]?.takeIf { id -> people.all.value.any { it.id == id } } ?: return null
        return tokens.of(id).refreshed(refused)?.also { owners[it.accessToken] = id }
    }

    override suspend fun save(token: AuthToken) { store()?.save(token) }
    override suspend fun clear() { store()?.clear() }
    override fun signedIn(): Boolean = store()?.signedIn() == true
}
