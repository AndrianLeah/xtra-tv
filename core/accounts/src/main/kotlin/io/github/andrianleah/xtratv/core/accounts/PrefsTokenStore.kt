package io.github.andrianleah.xtratv.core.accounts

import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps the token in app-private preferences and renews it shortly before it expires or when Twitch rejects it.
 * Signs out only when Twitch refuses the refresh token, never on a network failure; [onRefused] then says so (Plan 8:
 * the person stays on the TV, marked "Sign in again"). [onForgotten] has each sign-in that was still good when the person
 * was taken off the TV.
 */
class PrefsTokenStore(
    private val prefs: SharedPreferences,
    private val refresh: suspend (refreshToken: String) -> AuthToken,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
    private val onForgotten: (AuthToken) -> Unit = {},
    private val onRefused: () -> Unit = {},
) : TokenStore {
    private val lock = Mutex()

    /** The person is off the TV ([forget]): a renewal that ends after that must not write their sign-in again. */
    @Volatile private var forgotten = false

    override suspend fun current(): AuthToken? {
        val token = stored() ?: return null
        // A renewal that fails for a reason other than Twitch refusing it leaves the old token to try.
        return if (nowEpochSec() >= token.expiresAtEpochSec - 60) refreshed(token) ?: stored() else token
    }

    /**
     * A renewal goes on to its end even when the screen that asked is gone: Twitch takes the refresh token at once, and
     * only its answer works from then on.
     */
    override suspend fun refreshed(refused: AuthToken): AuthToken? = lock.withLock { withContext(NonCancellable) { renew(refused) } }

    private suspend fun renew(refused: AuthToken): AuthToken? {
        val token = stored() ?: return null
        // Renewed while this caller waited, or while the request that was refused was on its way: a refresh token works only once.
        if (token.accessToken != refused.accessToken) return token
        val refreshToken = token.refreshToken ?: return null
        return try {
            refresh(refreshToken).also { write(it) }
        } catch (e: TwitchHttpException) {
            // 400/401: Twitch no longer accepts this sign-in. Anything else may pass, so keep it.
            if (e.code == 400 || e.code == 401) {
                erase()
                onRefused()
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    /** The person is taken off the TV, their file with them. */
    @Synchronized
    fun forget() {
        stored()?.let(onForgotten)
        forgotten = true
    }

    override suspend fun save(token: AuthToken) = write(token)

    override fun signedIn(): Boolean = stored() != null

    /** On the disk before it returns: the old refresh token is spent, and the app may be killed at any moment. */
    private suspend fun write(token: AuthToken) = withContext(Dispatchers.IO) { writeNow(token) }

    @Synchronized
    private fun writeNow(token: AuthToken) {
        if (forgotten) return onForgotten(token)
        prefs.edit(commit = true) {
            putString(ACCESS, token.accessToken)
            putString(REFRESH, token.refreshToken)
            putLong(EXPIRES, token.expiresAtEpochSec)
        }
    }

    @Synchronized
    private fun erase() {
        if (!forgotten) prefs.edit { remove(ACCESS); remove(REFRESH); remove(EXPIRES) }
    }

    private fun stored(): AuthToken? = if (forgotten) null else prefs.getString(ACCESS, null)?.let {
        AuthToken(it, prefs.getString(REFRESH, null), prefs.getLong(EXPIRES, 0))
    }

    companion object {
        /** Moves a sign-in from [from] to [to], at once (the upgrade from 0.2 runs before anything reads it). */
        fun move(from: SharedPreferences, to: SharedPreferences) {
            val access = from.getString(ACCESS, null) ?: return
            to.edit().putString(ACCESS, access).putString(REFRESH, from.getString(REFRESH, null)).putLong(EXPIRES, from.getLong(EXPIRES, 0)).commit()
            from.edit().remove(ACCESS).remove(REFRESH).remove(EXPIRES).commit()
        }

        /** Whether [prefs] hold a sign-in. */
        fun holdsSignIn(prefs: SharedPreferences): Boolean = prefs.getString(ACCESS, null) != null

        private const val ACCESS = "access_token"
        private const val REFRESH = "refresh_token"
        private const val EXPIRES = "expires_at"
    }
}
