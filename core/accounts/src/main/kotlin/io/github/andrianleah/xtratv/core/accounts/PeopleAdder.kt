package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import java.util.UUID

/** What came of a finished sign-in; only [Added] saved anything. */
sealed interface AddResult {
    /** [person] is on the TV, and now watching. */
    data class Added(val person: Person) : AddResult

    /** Twitch could not say whose it is: the sign-in is good, and can be added later. */
    data object Unreachable : AddResult

    /** Twitch does not know this sign-in. */
    data object Refused : AddResult

    /** The TV holds [MAX_PEOPLE] others. */
    data object Full : AddResult
}

/** Adds the person a finished sign-in belongs to; safe to ask again with the same one. */
fun interface AccountAdder {
    suspend fun add(token: AuthToken): AddResult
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
    override suspend fun add(token: AuthToken): AddResult {
        val answer = quietly { listOfNotNull(identity.identity(token)) } ?: return AddResult.Unreachable
        val who = answer.firstOrNull() ?: return AddResult.Refused
        val stored = people.upsert(Person(newId(), who.id, who.login, who.displayName, who.pictureUrl, needsSignIn = false)) ?: return AddResult.Full
        tokens.of(stored.id).save(token)
        people.select(stored.id)
        return AddResult.Added(stored)
    }
}

/** A local id for a new person: it names their files, so letters and digits only. */
fun newPersonId(): String = UUID.randomUUID().toString().replace("-", "").take(12)
