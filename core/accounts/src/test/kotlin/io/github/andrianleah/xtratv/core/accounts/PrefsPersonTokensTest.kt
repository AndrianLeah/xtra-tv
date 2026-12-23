package io.github.andrianleah.xtratv.core.accounts

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PrefsPersonTokensTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val people = PrefsPeople(context.getSharedPreferences("people_test", Context.MODE_PRIVATE)) {}

    /** The sign-ins Twitch was asked to cancel. */
    private val revoked = mutableListOf<String>()

    private fun TestScope.personTokens(
        refresh: suspend (String) -> AuthToken = { error("unused") },
        revoke: suspend (String) -> Unit = { revoked += it },
    ) = PrefsPersonTokens(context, refresh, revoke, requests = backgroundScope) { people }

    @Test
    fun aRefusedRefreshMarksThePersonNotSignsOut() = runTest {
        people.upsert(Person("a", "1", "andrian", "Andrian", null))
        val tokens = personTokens(refresh = { throw TwitchHttpException(400, "refused") })
        tokens.of("a").save(AuthToken("old", "refresh", 0))

        assertNull(tokens.of("a").refreshed(AuthToken("old", "refresh", 0)))

        assertEquals(listOf(Person("a", "1", "andrian", "Andrian", null, needsSignIn = true)), people.all.value)
    }

    /** One store per person, so two callers share its lock and spend a refresh token once. */
    @Test
    fun eachPersonHasOneStore() = runTest {
        val tokens = personTokens()
        assertSame(tokens.of("a"), tokens.of("a"))
    }

    @Test
    fun deletingForgetsTheSignIn() = runTest {
        val tokens = personTokens()
        tokens.of("a").save(AuthToken("t", null, 4_000_000_000))

        tokens.delete("a")

        assertNull(tokens.of("a").current())
    }

    /** The TV's sign-ins never expire by themselves: one only deleted here would work for ever for whoever had copied it. */
    @Test
    fun deletingHasTwitchCancelTheSignIn() = runTest {
        personTokens().of("a").save(AuthToken("t", "refresh", 4_000_000_000))
        personTokens().of("b").save(AuthToken("other", null, 4_000_000_000))

        personTokens().delete("a") // opened by nobody since the app started
        runCurrent()

        assertEquals(listOf("t"), revoked)
    }

    /** Signing out never waits for Twitch, and works without a network. */
    @Test
    fun deletingDoesNotNeedTwitch() = runTest {
        val answer = CompletableDeferred<Unit>()
        val tokens = personTokens(revoke = { answer.await() })
        tokens.of("a").save(AuthToken("t", null, 4_000_000_000))

        tokens.delete("a")
        runCurrent()

        assertNull("before Twitch answers", tokens.of("a").current())
        answer.completeExceptionally(IOException("no network")) // it stays there: `runTest` fails on one nobody catches
        runCurrent()
    }

    /** A request of theirs refused at that very moment asks for the sign-in: it finds none to renew. */
    @Test
    fun whoAsksDuringTheDeletionFindsNoSignIn() = runTest {
        var found: Boolean? = null
        lateinit var tokens: PrefsPersonTokens
        val askingMeanwhile = object : ContextWrapper(context) {
            override fun deleteSharedPreferences(name: String): Boolean {
                found = tokens.of("a").signedIn()
                return super.deleteSharedPreferences(name)
            }
        }
        tokens = PrefsPersonTokens(askingMeanwhile, { error("unused") }, { revoked += it }, backgroundScope) { people }
        tokens.of("a").save(AuthToken("t", null, 4_000_000_000))

        tokens.delete("a")

        assertEquals(false, found)
    }

    /** Twitch refused it already ("Sign in again", then Remove from this TV): nothing is left to cancel. */
    @Test
    fun aRefusedSignInIsNotCancelled() = runTest {
        val tokens = personTokens(refresh = { throw TwitchHttpException(400, "refused") })
        tokens.of("a").save(AuthToken("old", "refresh", 0))
        assertNull(tokens.of("a").refreshed(AuthToken("old", "refresh", 0)))

        tokens.delete("a")
        runCurrent()

        assertEquals(emptyList<String>(), revoked)
    }

    /** Taken off the TV while Twitch answers a renewal: their sign-in does not come back on the disk, and the new one is cancelled too. */
    @Test
    fun aRenewalThatEndsAfterTheDeletionWritesNothing() = runTest {
        val answer = CompletableDeferred<AuthToken>()
        val tokens = personTokens(refresh = { answer.await() })
        val old = AuthToken("old", "refresh", 0)
        tokens.of("a").save(old)
        val asking = launch { val _ = tokens.of("a").refreshed(old) }
        runCurrent()

        tokens.delete("a")
        answer.complete(AuthToken("new", "new-refresh", 4_000_000_000))
        asking.join()

        runCurrent()
        assertNull(tokens.of("a").current())
        assertEquals(listOf("old", "new"), revoked)
        assertEquals(emptyMap<String, Any>(), context.getSharedPreferences(PrefsPersonTokens.prefsName("a"), Context.MODE_PRIVATE).all)
    }
}
