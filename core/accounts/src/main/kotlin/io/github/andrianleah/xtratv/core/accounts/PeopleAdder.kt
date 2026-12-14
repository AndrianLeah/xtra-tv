package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import kotlinx.coroutines.CancellationException
import java.util.UUID

/** A finished sign-in: the person it belongs to, now watching; null when nothing could be added. */
fun interface AccountAdder {
    suspend fun add(token: AuthToken): Person?
}

/**
 * Asks Twitch who [token] belongs to, then adds that person (or refreshes them, if they are already on the TV), keeps
 * the token as theirs and makes them the one watching. An account that cannot be read, or a full TV, saves nothing.
 */
class PeopleAdder(
    private val identity: IdentitySource,
    private val people: People,
    private val tokens: PersonTokens,
    private val newId: () -> String = ::newPersonId,
) : AccountAdder {
    override suspend fun add(token: AuthToken): Person? {
        val who = try {
            identity.identity(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return null
        val stored = people.upsert(Person(newId(), who.id, who.login, who.displayName, who.pictureUrl, needsSignIn = false)) ?: return null
        tokens.of(stored.id).save(token)
        people.select(stored.id)
        return stored
    }
}

/** A local id for a new person: it names their files, so letters and digits only. */
fun newPersonId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
