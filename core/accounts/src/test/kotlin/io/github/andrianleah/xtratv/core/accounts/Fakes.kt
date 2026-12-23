package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TokenStore

internal class MemoryTokens(var token: AuthToken? = null) : TokenStore {
    override suspend fun current() = token
    override suspend fun refreshed(refused: AuthToken): AuthToken? {
        if (token == refused) token = AuthToken(refused.accessToken + "-new", null, 0)
        return token
    }
    override suspend fun save(token: AuthToken) { this.token = token }
    override suspend fun clear() { token = null }
    override fun signedIn() = token != null
}

internal class MemoryPersonTokens : PersonTokens {
    val stores = mutableMapOf<String, MemoryTokens>()
    val deleted = mutableListOf<String>()
    override fun of(personId: String): MemoryTokens = stores.getOrPut(personId) { MemoryTokens() }
    override fun delete(personId: String) { deleted += personId; stores.remove(personId) }
}
