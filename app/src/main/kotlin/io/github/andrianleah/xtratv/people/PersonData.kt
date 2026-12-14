package io.github.andrianleah.xtratv.people

import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.player.DataStoreResumePositions
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.DataStoreSettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.settingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path

/**
 * The settings and resume points of the person watching ([current]), in `<root>/<id>/`. Only theirs are open: at a
 * change of person the previous person's DataStores are closed (their scope cancelled and joined, since DataStore
 * allows one instance per file) before the next person's open. The switch happens in the caller's thread, so the
 * stores are the new person's as soon as [current] changes.
 */
class PersonData(private val root: Path, current: StateFlow<Person?>, private val scope: CoroutineScope) {
    private class Open(val id: String, val job: Job, val settings: SettingsStore, val positions: ResumePositions)

    private var open: Open? = null
    private val _settings = MutableStateFlow<SettingsStore?>(null)
    private val _positions = MutableStateFlow<ResumePositions?>(null)
    val settings: StateFlow<SettingsStore?> = _settings.asStateFlow()
    val positions: StateFlow<ResumePositions?> = _positions.asStateFlow()

    init {
        scope.launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) { current.collect { switchTo(it) } }
    }

    /** Removes [id]'s files, closing them first if they are open. */
    @Synchronized
    fun delete(id: String) {
        if (open?.id == id) switchTo(null)
        FileSystem.SYSTEM.deleteRecursively(root / id)
    }

    @Synchronized
    private fun switchTo(person: Person?) {
        if (person?.id == open?.id) return
        open?.let { previous -> runBlocking { previous.job.cancelAndJoin() } }
        open = null
        if (person == null) {
            _settings.value = null
            _positions.value = null
            return
        }
        val dir = root / person.id
        FileSystem.SYSTEM.createDirectories(dir)
        val job = SupervisorJob()
        val files = CoroutineScope(Dispatchers.IO + job)
        val next = Open(
            person.id,
            job,
            DataStoreSettingsStore(settingsDataStore(dir / "settings.preferences_pb", files)),
            DataStoreResumePositions(settingsDataStore(dir / "vod_positions.preferences_pb", files)),
        )
        open = next
        _settings.value = next.settings
        _positions.value = next.positions
    }
}
