package io.github.andrianleah.xtratv.core.accounts

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PeopleTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("people_test", Context.MODE_PRIVATE)
    private val deleted = mutableListOf<String>()

    private fun people() = PrefsPeople(prefs) { deleted += it }
    private fun person(id: String, twitchId: String = "t$id") = Person(id, twitchId, "p$id", "P$id", null)

    @Test
    fun addingTheSameAccountUpdatesIt() {
        val people = people()
        people.upsert(Person("a", "123", "andrian", "Andrian", null))

        val stored = people.upsert(Person("b", "123", "andrian", "Andrian L", "https://pic"))

        assertEquals("a", stored?.id)
        assertEquals(listOf(Person("a", "123", "andrian", "Andrian L", "https://pic")), people.all.value)
    }

    @Test
    fun aSixthPersonIsRefused() {
        val people = people()
        (1..MAX_PEOPLE).forEach { people.upsert(person("$it")) }

        assertNull(people.upsert(person("6")))
        assertEquals(MAX_PEOPLE, people.all.value.size)
    }

    @Test
    fun selectingRemembersTheLastWatcher() {
        val people = people()
        people.upsert(person("a"))
        people.upsert(person("b"))

        people.select("b")

        assertEquals("b", people.current.value?.id)
        assertEquals("b", people.lastWatched)
    }

    @Test
    fun removingDeletesTheirDataAndClearsChoices() {
        val people = people()
        people.upsert(person("a"))
        people.upsert(person("b"))
        people.select("a")
        people.setAtStart(AtStart.OpenAs("a"))

        people.remove("a")

        assertEquals(listOf("a"), deleted)
        assertEquals(listOf("b"), people.all.value.map { it.id })
        assertEquals(AtStart.Ask, people.atStart.value)
        assertNull(people.current.value)
        assertNull(people.lastWatched)
    }

    @Test
    fun theListSurvivesARestart() {
        people().apply {
            upsert(person("a"))
            upsert(person("b"))
            select("b")
            setAtStart(AtStart.OpenAs("a"))
        }

        val again = people()

        assertEquals(listOf(person("a"), person("b")), again.all.value)
        assertEquals("b", again.current.value?.id)
        assertEquals("b", again.lastWatched)
        assertEquals(AtStart.OpenAs("a"), again.atStart.value)
    }

    @Test
    fun needsSignInIsKept() {
        people().apply {
            upsert(person("a"))
            setNeedsSignIn("a", true)
        }

        assertTrue(people().all.value.single().needsSignIn)
    }

    @Test
    fun aTvHasRoomForFive() {
        assertEquals(true, (1 until MAX_PEOPLE).map { person("$it") }.leaveRoom())
        assertEquals(false, (1..MAX_PEOPLE).map { person("$it") }.leaveRoom())
    }
}
