package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import kotlinx.coroutines.CancellationException

/**
 * Once per app start: each person's name and picture as Twitch has them now (they change), and the identity of the
 * person moved over from 0.2. Whatever fails leaves the person as they are.
 */
class IdentityRefresh(private val people: People, private val tokens: PersonTokens, private val identity: IdentitySource) {
    suspend fun refresh() {
        for (person in people.all.value) {
            if (person.needsSignIn) continue
            val who = try {
                val token = tokens.of(person.id).current() ?: continue
                identity.identity(token)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } ?: continue
            people.upsert(person.copy(twitchId = who.id, login = who.login, displayName = who.displayName, pictureUrl = who.pictureUrl))
        }
    }
}
