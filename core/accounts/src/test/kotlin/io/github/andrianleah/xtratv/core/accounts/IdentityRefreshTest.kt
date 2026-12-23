package io.github.andrianleah.xtratv.core.accounts

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class IdentityRefreshTest {
    private val people = PrefsPeople(ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("p", Context.MODE_PRIVATE)) {}
    private val tokens = MemoryPersonTokens()

    @Test
    fun namesAndPicturesAreRefreshed() = runTest {
        people.upsert(Person("a", "123", "andrian", "Old name", null))
        tokens.of("a").token = AuthToken("ta", null, 0)

        IdentityRefresh(people, tokens) { TwitchIdentity("123", "andrian", "Andrian", "https://pic") }.refresh()

        assertEquals(listOf(Person("a", "123", "andrian", "Andrian", "https://pic")), people.all.value)
    }

    /** Review Focus 1: the person moved over from 0.2 gets their name at the first start that reaches Twitch. */
    @Test
    fun aPersonWithoutIdentityGetsOne() = runTest {
        people.upsert(Person("a", null, null, null, null))
        tokens.of("a").token = AuthToken("ta", null, 0)

        IdentityRefresh(people, tokens) { token -> TwitchIdentity("123", "andrian", "Andrian", null).takeIf { token.accessToken == "ta" } }.refresh()

        assertEquals(listOf(Person("a", "123", "andrian", "Andrian", null)), people.all.value)
    }

    @Test
    fun aFailedRefreshKeepsThePerson() = runTest {
        val before = Person("a", "123", "andrian", "Andrian", null)
        people.upsert(before)
        tokens.of("a").token = AuthToken("ta", null, 0)

        IdentityRefresh(people, tokens) { throw IOException("offline") }.refresh()
        IdentityRefresh(people, tokens) { null }.refresh()

        assertEquals(listOf(before), people.all.value)
    }

    /** Taken off the TV while Twitch answers: they do not come back, and without a sign-in at that. */
    @Test
    fun aPersonRemovedMeanwhileStaysRemoved() = runTest {
        people.upsert(Person("a", "123", "andrian", "Andrian", null))
        tokens.of("a").token = AuthToken("ta", null, 0)

        IdentityRefresh(people, tokens) { people.remove("a"); TwitchIdentity("123", "andrian", "Andrian", null) }.refresh()

        assertEquals(emptyList<Person>(), people.all.value)
    }

    /** Twitch refused their sign-in meanwhile: only the name and the picture change. */
    @Test
    fun aSignInRefusedMeanwhileStaysRefused() = runTest {
        people.upsert(Person("a", "123", "andrian", "Old name", null))
        tokens.of("a").token = AuthToken("ta", null, 0)

        IdentityRefresh(people, tokens) { people.setNeedsSignIn("a", true); TwitchIdentity("123", "andrian", "Andrian", null) }.refresh()

        assertEquals(listOf(Person("a", "123", "andrian", "Andrian", null, needsSignIn = true)), people.all.value)
    }
}
