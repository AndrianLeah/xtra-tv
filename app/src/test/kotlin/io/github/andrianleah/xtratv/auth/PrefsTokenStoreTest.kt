package io.github.andrianleah.xtratv.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrefsTokenStoreTest {
    private val now = 1_800_000_000L
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("tokens_test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val stored = AuthToken("old-access", "old-refresh", now + 30)

    private suspend fun provider(refresh: suspend (String) -> AuthToken) =
        PrefsTokenStore(prefs, refresh) { now }.also { it.save(stored) }

    @Test
    fun keepsTokenWhenRefreshFailsOnNetwork() = runTest {
        val tokens = provider { throw IOException("Wi-Fi dropped") }

        assertEquals(stored, tokens.current())
        assertEquals("the token is still stored for the next try", stored, tokens.current())
    }

    @Test
    fun clearsTokenWhenTwitchRejectsRefresh() = runTest {
        val tokens = provider { throw TwitchHttpException(400, """{"status":400,"message":"Invalid refresh token"}""") }

        assertNull(tokens.refreshed(stored))
        assertNull(tokens.current())
    }

    @Test
    fun concurrentRefreshesSpendRefreshTokenOnce() = runTest {
        val used = mutableListOf<String>()
        val tokens = provider { refreshToken ->
            used += refreshToken
            delay(100)
            AuthToken("new-access-${used.size}", "new-refresh-${used.size}", now + 14_400)
        }

        val results = List(2) { async { tokens.refreshed(stored) } }.awaitAll()

        assertEquals(listOf("old-refresh"), used)
        assertEquals(listOf("new-access-1", "new-access-1"), results.map { it?.accessToken })
    }

    @Test
    fun signedInFollowsStoredToken() = runTest {
        val tokens = PrefsTokenStore(prefs, { error("no refresh") }) { now }

        assertEquals(false, tokens.signedIn())
        tokens.save(stored)
        assertEquals(true, tokens.signedIn())
        tokens.clear()
        assertEquals(false, tokens.signedIn())
    }

    /** Plan 8: a refusal marks the person "Sign in again" instead of signing the TV out; a network failure does not. */
    @Test
    fun aRefusedRefreshIsReported() = runTest {
        var refused = 0
        PrefsTokenStore(prefs, { throw IOException("Wi-Fi dropped") }, { now }) { refused++ }.also { it.save(stored) }.refreshed(stored)
        assertEquals(0, refused)

        PrefsTokenStore(prefs, { throw TwitchHttpException(401, "refused") }, { now }) { refused++ }.refreshed(stored)
        assertEquals(1, refused)
    }

    /** The screen that asked is gone (Back, another tab), Twitch has spent the refresh token all the same: only its answer works from now on. */
    @Test
    fun aRenewalIsKeptEvenWhenItsCallerIsGone() = runTest {
        val used = mutableListOf<String>()
        val answer = CompletableDeferred<AuthToken>()
        val tokens = provider { refreshToken ->
            used += refreshToken
            if (used.size == 1) answer.await() else AuthToken("newest", "newest-refresh", now + 14_400)
        }
        val asking = launch { val _ = tokens.refreshed(stored) }
        runCurrent()
        asking.cancel()
        val renewed = AuthToken("new-access", "new-refresh", now + 14_400)
        answer.complete(renewed)
        asking.join()

        assertEquals(renewed, tokens.current())
        assertEquals("newest", tokens.refreshed(renewed)?.accessToken)
        assertEquals(listOf("old-refresh", "new-refresh"), used)
    }

    /** Two requests sent with the old token, the second refused only after the renewal: it gets the new token, and nothing more is spent. */
    @Test
    fun aLateRefusalOfTheOldTokenSpendsNothing() = runTest {
        val used = mutableListOf<String>()
        val tokens = provider { used += it; AuthToken("new-access-${used.size}", "new-refresh-${used.size}", now + 14_400) }

        assertEquals("new-access-1", tokens.refreshed(stored)?.accessToken)
        assertEquals("new-access-1", tokens.refreshed(stored)?.accessToken)
        assertEquals(listOf("old-refresh"), used)
    }
}
