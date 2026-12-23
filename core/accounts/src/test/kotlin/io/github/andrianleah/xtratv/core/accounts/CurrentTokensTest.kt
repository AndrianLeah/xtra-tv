package io.github.andrianleah.xtratv.core.accounts

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.AuthToken
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CurrentTokensTest {
    private val people = PrefsPeople(ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("p", Context.MODE_PRIVATE)) {}
    private val tokens = MemoryPersonTokens()
    private val current = CurrentTokens(people, tokens)

    @Test
    fun theTokenFollowsTheCurrentPerson() = runTest {
        people.upsert(Person("a", "1", "a", "A", null))
        people.upsert(Person("b", "2", "b", "B", null))
        tokens.of("a").token = AuthToken("ta", null, 0)
        tokens.of("b").token = AuthToken("tb", null, 0)

        people.select("a")
        assertEquals("ta", current.current()?.accessToken)
        people.select("b")
        assertEquals("tb", current.current()?.accessToken)
        current.save(AuthToken("tb2", null, 0))
        assertEquals("tb2", tokens.of("b").token?.accessToken)
        assertEquals("ta", tokens.of("a").token?.accessToken)
    }

    @Test
    fun nobodyIsSignedOut() = runTest {
        current.save(AuthToken("t", null, 0))

        assertNull(current.current())
        assertNull(current.refreshed(AuthToken("t", null, 0)))
        assertFalse(current.signedIn())
        assertEquals(emptyMap<String, MemoryTokens>(), tokens.stores)
    }

    /** An unfollow asked by A ends after B has taken the remote: it stays A's, and B's token is neither sent nor renewed for it. */
    @Test
    fun aRefusedTokenIsRenewedAsTheirsWhoeverWatchesNow() = runTest {
        people.upsert(Person("a", "1", "a", "A", null))
        people.upsert(Person("b", "2", "b", "B", null))
        tokens.of("a").token = AuthToken("ta", null, 0)
        tokens.of("b").token = AuthToken("tb", null, 0)
        people.select("a")
        val sent = checkNotNull(current.current())

        people.select("b")
        assertEquals("ta-new", current.refreshed(sent)?.accessToken)
        assertEquals("tb", tokens.of("b").token?.accessToken)

        people.remove("a")
        assertNull("taken off the TV: nobody's token takes its place", current.refreshed(AuthToken("ta-new", null, 0)))
    }
}
