package io.github.andrianleah.xtratv.people

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.andrianleah.xtratv.core.accounts.CurrentTokens
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.accounts.PrefsPeople
import io.github.andrianleah.xtratv.core.accounts.PrefsPersonTokens
import io.github.andrianleah.xtratv.core.model.AuthToken
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Upgrading from 0.2.x: today's sign-in, settings and resume points become the first person's. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LegacyMoveTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val legacy = context.getSharedPreferences("xtratv_auth", Context.MODE_PRIVATE)
    private val people = PrefsPeople(context.getSharedPreferences("xtratv_people", Context.MODE_PRIVATE)) {}
    private val datastore = File(context.filesDir, "datastore")
    private val far = 4_000_000_000L
    private var ids = 0

    private fun move() = LegacyMove(context, people) { "p${++ids}" }.run()

    @Before
    fun oldInstall() {
        datastore.mkdirs()
        File(datastore, "settings.preferences_pb").writeText("S")
        File(datastore, "vod_positions.preferences_pb").writeText("V")
    }

    private fun signedIn() = legacy.edit()
        .putString("access_token", "old-access").putString("refresh_token", "old-refresh").putLong("expires_at", far)
        .putString("device_id", "0123456789abcdef0123456789abcdef").commit()

    @Test
    fun theOldSignInBecomesTheFirstPerson() {
        signedIn()

        move()

        assertEquals(listOf(Person("p1", null, null, null, null)), people.all.value)
        assertEquals("p1", people.current.value?.id)
        val mine = context.getSharedPreferences("xtratv_auth_p1", Context.MODE_PRIVATE)
        assertEquals("old-access", mine.getString("access_token", null))
        assertEquals("old-refresh", mine.getString("refresh_token", null))
        assertEquals(far, mine.getLong("expires_at", 0))
        assertNull(legacy.getString("access_token", null))
        assertEquals("0123456789abcdef0123456789abcdef", legacy.getString("device_id", null))
        assertEquals("S", File(datastore, "people/p1/settings.preferences_pb").readText())
        assertTrue("the TV's own settings stay", File(datastore, "settings.preferences_pb").exists())
        assertEquals("V", File(datastore, "people/p1/vod_positions.preferences_pb").readText())
        assertFalse(File(datastore, "vod_positions.preferences_pb").exists())
    }

    @Test
    fun theMoveRunsOnce() {
        signedIn()

        move()
        signedIn()
        move()

        assertEquals(listOf("p1"), people.all.value.map { it.id })
    }

    @Test
    fun withoutAnOldSignInNothingMoves() {
        move()

        assertEquals(emptyList<Person>(), people.all.value)
        assertFalse(File(datastore, "people").exists())
        assertTrue(File(datastore, "vod_positions.preferences_pb").exists())
    }

    /** Review Focus 1: no network needed; the old token plays at once, the name comes later. */
    @Test
    fun theMoveWorksOffline() = runTest {
        signedIn()

        move()

        val tokens = CurrentTokens(people, PrefsPersonTokens(context, { error("no network") }) { people })
        assertEquals(AuthToken("old-access", "old-refresh", far), tokens.current())
    }
}
