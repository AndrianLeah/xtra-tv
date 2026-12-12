package io.github.andrianleah.xtratv.debug

import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.DeviceCodeAuth
import io.github.andrianleah.xtratv.core.twitch.TokenProvider
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Keeps the token in app-private preferences and renews it shortly before it expires or when Twitch rejects it. */
class PrefsTokenProvider(
    private val prefs: SharedPreferences,
    private val auth: DeviceCodeAuth,
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) : TokenProvider {
    private val lock = Mutex()

    override suspend fun current(): AuthToken? {
        val token = stored() ?: return null
        return if (nowEpochSec() >= token.expiresAtEpochSec - 60) refreshed() else token
    }

    override suspend fun refreshed(): AuthToken? = lock.withLock {
        val refreshToken = stored()?.refreshToken ?: return@withLock null
        runCatching { auth.refresh(refreshToken) }
            .onSuccess(::save)
            .onFailure { clear() }
            .getOrNull()
    }

    fun save(token: AuthToken) = prefs.edit {
        putString(ACCESS, token.accessToken)
        putString(REFRESH, token.refreshToken)
        putLong(EXPIRES, token.expiresAtEpochSec)
    }

    fun clear() = prefs.edit { remove(ACCESS); remove(REFRESH); remove(EXPIRES) }

    private fun stored(): AuthToken? = prefs.getString(ACCESS, null)?.let {
        AuthToken(it, prefs.getString(REFRESH, null), prefs.getLong(EXPIRES, 0))
    }

    private companion object {
        const val ACCESS = "access_token"
        const val REFRESH = "refresh_token"
        const val EXPIRES = "expires_at"
    }
}
