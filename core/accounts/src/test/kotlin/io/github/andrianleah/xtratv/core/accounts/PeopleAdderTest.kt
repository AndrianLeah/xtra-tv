package io.github.andrianleah.xtratv.core.accounts

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PeopleAdderTest {
    private val people = PrefsPeople(ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("p", Context.MODE_PRIVATE)) {}
    private val tokens = MemoryPersonTokens()
    private val token = AuthToken("new", "refresh", 0)
    private val andrian = TwitchIdentity("123", "andrian", "Andrian", "https://pic")
    private var ids = 0

    private fun adder(identity: IdentitySource) = PeopleAdder(identity, people, tokens) { "n${++ids}" }

    @Test
    fun addingSavesTheTokenAndSelects() = runTest {
        val added = adder { andrian }.add(token)

        assertEquals(AddResult.Added(Person("n1", "123", "andrian", "Andrian", "https://pic")), added)
        assertEquals(token, tokens.of("n1").token)
        assertEquals("n1", people.current.value?.id)
    }

    @Test
    fun addingTheSameAccountRefreshesIt() = runTest {
        people.upsert(Person("a", "123", "andrian", "Andrian", null, needsSignIn = true))
        tokens.of("a").token = AuthToken("old", null, 0)

        val added = adder { andrian }.add(token)

        assertEquals(AddResult.Added(people.all.value.single()), added)
        assertEquals(listOf(Person("a", "123", "andrian", "Andrian", "https://pic", needsSignIn = false)), people.all.value)
        assertEquals(token, tokens.of("a").token)
        assertEquals("a", people.current.value?.id)
    }

    @Test
    fun anUnreadableAccountSavesNothing() = runTest {
        assertEquals(AddResult.Refused, adder { null }.add(token))
        assertEquals(AddResult.Unreachable, adder { throw IOException("offline") }.add(token))

        assertEquals(emptyList<Person>(), people.all.value)
        assertEquals(emptyMap<String, MemoryTokens>(), tokens.stores)
    }

    @Test
    fun aFullTvSavesNothing() = runTest {
        (1..MAX_PEOPLE).forEach { people.upsert(Person("p$it", "$it", "p$it", "P$it", null)) }
        people.select("p1")

        assertEquals(AddResult.Full, adder { andrian }.add(token))

        assertEquals(MAX_PEOPLE, people.all.value.size)
        assertEquals(emptyMap<String, MemoryTokens>(), tokens.stores)
        assertEquals("p1", people.current.value?.id)
    }
}
