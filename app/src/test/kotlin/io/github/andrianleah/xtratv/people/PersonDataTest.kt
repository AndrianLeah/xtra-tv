package io.github.andrianleah.xtratv.people

import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.settings.SwitchSetting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Only the person watching has their files open; each person's settings and positions are their own. */
class PersonDataTest {
    @get:Rule val folder = TemporaryFolder()
    private val chat = SwitchSetting("chat.shown", 0, true)
    private val a = Person("a", "1", "a", "A", null)
    private val b = Person("b", "2", "b", "B", null)
    private val current = MutableStateFlow<Person?>(a)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val root by lazy { folder.root.toOkioPath() }
    private val data by lazy { PersonData(root, current, scope) }

    @After fun tearDown() = scope.cancel()

    @Test
    fun eachPersonHasTheirOwnFiles() = runBlocking {
        data.settings.value!!.set(chat, false)
        data.positions.value!!.set("v1", 120_000, 3_600_000)
        assertTrue(File(folder.root, "a/settings.preferences_pb").exists())
        assertTrue(File(folder.root, "a/vod_positions.preferences_pb").exists())

        current.value = b

        assertEquals(true, data.settings.first { it != null }!!.flow(chat).first())
        assertEquals(null, data.positions.value!!.get("v1"))
    }

    @Test
    fun switchingBackReopensTheFiles() = runBlocking {
        data.settings.value!!.set(chat, false)

        current.value = b
        data.settings.value!!.flow(chat).first()
        current.value = a

        // A second DataStore on a file still open would throw here: a's first one was closed at the switch.
        assertEquals(false, data.settings.value!!.flow(chat).first())
    }

    @Test
    fun deletingRemovesTheirFolder() = runBlocking {
        data.settings.value!!.set(chat, false)
        current.value = null

        data.delete("a")

        assertFalse(File(folder.root, "a").exists())
    }
}
