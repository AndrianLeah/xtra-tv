package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import io.github.andrianleah.xtratv.core.twitch.TokenProvider

/**
 * Once per app start: each person's name and picture as Twitch has them now (they change), and the identity of the
 * person moved over from 0.2. A sign-in Twitch no longer takes is renewed once, as for any request; whatever fails leaves
 * the person as they are.
 */
class IdentityRefresh(private val people: People, private val tokens: PersonTokens, private val identity: IdentitySource) {
    suspend fun refresh() {
        for (person in people.all.value) {
            if (person.needsSignIn) continue
            val who = quietly { whoIs(tokens.of(person.id)) } ?: continue
            people.identify(person.id, who)
        }
    }

    private suspend fun whoIs(signIn: TokenProvider): TwitchIdentity? {
        val token = signIn.current() ?: return null
        return identity.identity(token) ?: signIn.refreshed(token)?.let { identity.identity(it) }
    }
}
