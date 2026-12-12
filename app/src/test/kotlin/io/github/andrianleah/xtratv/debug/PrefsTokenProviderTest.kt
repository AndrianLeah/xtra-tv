package io.github.andrianleah.xtratv.debug

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrefsTokenProviderTest {
    private val now = 1_800_000_000L
    private val prefs = ApplicationProvider.getApplicationContext<Context>()
        .getSharedPreferences("tokens_test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val stored = AuthToken("old-access", "old-refresh", now + 30)

    private fun provider(refresh: suspend (String) -> AuthToken) =
        PrefsTokenProvider(prefs, refresh) { now }.also { it.save(stored) }

    @Test
    fun keepsTokenWhenRefreshFailsOnNetwork() = runTest {
        val tokens = provider { throw IOException("Wi-Fi dropped") }

        assertEquals(stored, tokens.current())
        assertEquals("the token is still stored for the next try", stored, tokens.current())
    }

    @Test
    fun clearsTokenWhenTwitchRejectsRefresh() = runTest {
        val tokens = provider { throw TwitchHttpException(400, """{"status":400,"message":"Invalid refresh token"}""") }

        assertNull(tokens.refreshed())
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

        val results = List(2) { async { tokens.refreshed() } }.awaitAll()

        assertEquals(listOf("old-refresh"), used)
        assertEquals(listOf("new-access-1", "new-access-1"), results.map { it?.accessToken })
    }
}
