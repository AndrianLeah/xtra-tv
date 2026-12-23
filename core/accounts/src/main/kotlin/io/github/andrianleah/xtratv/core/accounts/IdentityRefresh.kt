package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.twitch.IdentitySource

/**
 * Once per app start: each person's name and picture as Twitch has them now (they change), and the identity of the
 * person moved over from 0.2. Whatever fails leaves the person as they are.
 */
class IdentityRefresh(private val people: People, private val tokens: PersonTokens, private val identity: IdentitySource) {
    suspend fun refresh() {
        for (person in people.all.value) {
            if (person.needsSignIn) continue
            val who = quietly { tokens.of(person.id).current()?.let { identity.identity(it) } } ?: continue
            people.identify(person.id, who)
        }
    }
}
