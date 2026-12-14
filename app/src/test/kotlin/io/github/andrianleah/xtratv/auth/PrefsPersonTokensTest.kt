package io.github.andrianleah.xtratv.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.accounts.PrefsPeople
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrefsPersonTokensTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val people = PrefsPeople(context.getSharedPreferences("people_test", Context.MODE_PRIVATE)) {}

    @Test
    fun aRefusedRefreshMarksThePersonNotSignsOut() = runTest {
        people.upsert(Person("a", "1", "andrian", "Andrian", null))
        val tokens = PrefsPersonTokens(context, { throw TwitchHttpException(400, "refused") }) { people }
        tokens.of("a").save(AuthToken("old", "refresh", 0))

        assertNull(tokens.of("a").refreshed())

        assertEquals(listOf(Person("a", "1", "andrian", "Andrian", null, needsSignIn = true)), people.all.value)
    }

    /** One store per person, so two callers share its lock and spend a refresh token once. */
    @Test
    fun eachPersonHasOneStore() {
        val tokens = PrefsPersonTokens(context, { error("unused") }) { people }
        assertSame(tokens.of("a"), tokens.of("a"))
    }

    @Test
    fun deletingForgetsTheSignIn() = runTest {
        val tokens = PrefsPersonTokens(context, { error("unused") }) { people }
        tokens.of("a").save(AuthToken("t", null, 4_000_000_000))

        tokens.delete("a")

        assertNull(tokens.of("a").current())
    }
}
