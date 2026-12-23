package io.github.andrianleah.xtratv.core.accounts

import android.content.Context
import io.github.andrianleah.xtratv.core.model.AuthToken
import java.util.concurrent.ConcurrentHashMap

/**
 * Each person's sign-in in their own preferences file, [TV_PREFS] and their id. Twitch refusing a renewal marks the person
 * "Sign in again" instead of signing anyone out. [people] is read lazily: the people list deletes through this class.
 */
class PrefsPersonTokens(
    private val context: Context,
    private val refresh: suspend (refreshToken: String) -> AuthToken,
    private val people: () -> People,
) : PersonTokens {
    private val stores = ConcurrentHashMap<String, PrefsTokenStore>()

    override fun of(personId: String): PrefsTokenStore = stores.getOrPut(personId) {
        PrefsTokenStore(
            context.getSharedPreferences(prefsName(personId), Context.MODE_PRIVATE),
            refresh,
            onRefused = { people().setNeedsSignIn(personId, true) },
        )
    }

    override fun delete(personId: String) {
        stores.remove(personId)?.forget()
        context.deleteSharedPreferences(prefsName(personId))
    }

    companion object {
        /** The TV's own: its device id, and until 0.2 its one sign-in. These names are on every TV: they never change. */
        const val TV_PREFS = "xtratv_auth"

        fun prefsName(personId: String) = "${TV_PREFS}_$personId"
    }
}
