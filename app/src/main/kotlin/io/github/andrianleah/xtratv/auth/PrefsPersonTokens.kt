package io.github.andrianleah.xtratv.auth

import android.content.Context
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.PersonTokens
import io.github.andrianleah.xtratv.core.model.AuthToken
import java.util.concurrent.ConcurrentHashMap

/**
 * Each person's sign-in in their own preferences file, `xtratv_auth_<id>`. Twitch refusing a renewal marks the person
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
        fun prefsName(personId: String) = "xtratv_auth_$personId"
    }
}
