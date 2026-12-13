package io.github.andrianleah.xtratv.auth

import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Keeps the token in app-private preferences and renews it shortly before it expires or when Twitch rejects it.
 * Signs out only when Twitch refuses the refresh token, never on a network failure.
 */
class PrefsTokenStore(
    private val prefs: SharedPreferences,
    private val refresh: suspend (refreshToken: String) -> AuthToken,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) : TokenStore {
    private val lock = Mutex()

    override suspend fun current(): AuthToken? {
        val token = stored() ?: return null
        // A renewal that fails for a reason other than Twitch refusing it leaves the old token to try.
        return if (nowEpochSec() >= token.expiresAtEpochSec - 60) refreshed() ?: stored() else token
    }

    override suspend fun refreshed(): AuthToken? {
        val seen = stored()
        return lock.withLock {
            val token = stored() ?: return@withLock null
            // Renewed by another caller while this one waited: a refresh token works only once.
            if (token.accessToken != seen?.accessToken) return@withLock token
            val refreshToken = token.refreshToken ?: return@withLock null
            try {
                refresh(refreshToken).also(::write)
            } catch (e: CancellationException) {
                throw e
            } catch (e: TwitchHttpException) {
                // 400/401: Twitch no longer accepts this sign-in. Anything else may pass, so keep it.
                if (e.code == 400 || e.code == 401) erase()
                null
            } catch (e: Exception) {
                null
            }
        }
    }

    override suspend fun save(token: AuthToken) = write(token)

    override suspend fun clear() = erase()

    override fun signedIn(): Boolean = stored() != null

    private fun write(token: AuthToken) = prefs.edit {
        putString(ACCESS, token.accessToken)
        putString(REFRESH, token.refreshToken)
        putLong(EXPIRES, token.expiresAtEpochSec)
    }

    private fun erase() = prefs.edit { remove(ACCESS); remove(REFRESH); remove(EXPIRES) }

    private fun stored(): AuthToken? = prefs.getString(ACCESS, null)?.let {
        AuthToken(it, prefs.getString(REFRESH, null), prefs.getLong(EXPIRES, 0))
    }

    private companion object {
        const val ACCESS = "access_token"
        const val REFRESH = "refresh_token"
        const val EXPIRES = "expires_at"
    }
}
