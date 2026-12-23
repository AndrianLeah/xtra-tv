package io.github.andrianleah.xtratv.core.accounts

import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import kotlinx.serialization.Serializable

/**
 * Someone who watches on this TV: a Twitch account. [id] is local and names the person's files; [twitchId] and the
 * rest are null until Twitch has said who the account is (the person moved over from 0.2, before the first answer).
 * [needsSignIn]: Twitch refused the sign-in; the person stays, with their settings, until they sign in again.
 */
@Serializable
data class Person(
    val id: String,
    val twitchId: String?,
    val login: String?,
    val displayName: String?,
    val pictureUrl: String?,
    val needsSignIn: Boolean = false,
)

/** This person with the name and picture Twitch gives them now. */
fun Person.identified(who: TwitchIdentity): Person = copy(twitchId = who.id, login = who.login, displayName = who.displayName, pictureUrl = who.pictureUrl)

/** Who opens the app when it starts: ask, or always one person (Settings → Account → At start). Per TV. */
sealed interface AtStart {
    data object Ask : AtStart
    data class OpenAs(val personId: String) : AtStart
}

/** A household: at most this many people on one TV, so "Who's watching?" stays on one row. */
const val MAX_PEOPLE = 5

/** Whether the TV has room for one more than these. */
fun List<Person>.leaveRoom(): Boolean = size < MAX_PEOPLE
