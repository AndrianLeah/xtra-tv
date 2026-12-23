package io.github.andrianleah.xtratv.core.accounts

import android.content.Context
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Each person's sign-in in their own preferences file, [TV_PREFS] and their id. Twitch refusing a renewal marks the person
 * "Sign in again" instead of signing anyone out. A sign-in deleted here is cancelled at Twitch too ([revoke]), asked once
 * and in the background ([requests]): whoever signs out never waits for it, and offline it is only deleted. [people] is
 * read lazily: the people list deletes through this class.
 */
class PrefsPersonTokens(
    private val context: Context,
    private val refresh: suspend (refreshToken: String) -> AuthToken,
    private val revoke: suspend (accessToken: String) -> Unit,
    private val requests: CoroutineScope,
    private val people: () -> People,
) : PersonTokens {
    private val stores = ConcurrentHashMap<String, PrefsTokenStore>()

    override fun of(personId: String): PrefsTokenStore = stores.getOrPut(personId) {
        PrefsTokenStore(
            context.getSharedPreferences(prefsName(personId), Context.MODE_PRIVATE),
            refresh,
            onForgotten = { token -> requests.launch { val _ = quietly { revoke(token.accessToken) } } },
            onRefused = { people().setNeedsSignIn(personId, true) },
        )
    }

    override fun delete(personId: String) {
        of(personId).forget()
        context.deleteSharedPreferences(prefsName(personId))
        stores.remove(personId) // last: until the file is gone, who asks gets the store that has forgotten them
    }

    companion object {
        /** The TV's own: its device id, and until 0.2 its one sign-in. These names are on every TV: they never change. */
        const val TV_PREFS = "xtratv_auth"

        fun prefsName(personId: String) = "${TV_PREFS}_$personId"
    }
}
