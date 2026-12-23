package io.github.andrianleah.xtratv.core.accounts

import android.content.SharedPreferences
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/** The people on this TV, who is watching now, and the TV's own choices about them. */
interface People {
    val all: StateFlow<List<Person>>
    val current: StateFlow<Person?>
    val atStart: StateFlow<AtStart>
    /** Who watched last: the focus on "Who's watching?". */
    val lastWatched: String?

    /**
     * Adds [person], or replaces the one with the same Twitch account (or the same [Person.id]), keeping that one's id
     * and place in the list. Returns what was stored; null when the TV already holds [MAX_PEOPLE] others.
     */
    fun upsert(person: Person): Person?

    /** Who [id] is on Twitch now; everything else about them stays, and someone taken off the TV does not come back. */
    fun identify(id: String, identity: TwitchIdentity)

    /** [id] is now watching, and is the last who watched. */
    fun select(id: String)

    /** Takes [id] off the TV with their data; the choices that named them go back to their defaults. */
    fun remove(id: String)

    fun setNeedsSignIn(id: String, needs: Boolean)

    fun setAtStart(choice: AtStart)
}

/** [People] in SharedPreferences: read synchronously, so the start screen is known before the first frame. */
class PrefsPeople(private val prefs: SharedPreferences, private val deleteData: (id: String) -> Unit) : People {
    private val json = Json { ignoreUnknownKeys = true }
    private val _all = MutableStateFlow(readPeople())
    private val _current = MutableStateFlow(prefs.getString(CURRENT, null)?.let { id -> _all.value.find { it.id == id } })
    private val _atStart = MutableStateFlow(prefs.getString(AT_START, null)?.takeIf { it.isNotEmpty() }?.let { AtStart.OpenAs(it) } ?: AtStart.Ask)

    override val all: StateFlow<List<Person>> = _all.asStateFlow()
    override val current: StateFlow<Person?> = _current.asStateFlow()
    override val atStart: StateFlow<AtStart> = _atStart.asStateFlow()
    override val lastWatched: String? get() = prefs.getString(LAST, null)

    @Synchronized
    override fun upsert(person: Person): Person? {
        val people = _all.value
        val at = people.indexOfFirst { it.id == person.id || (person.twitchId != null && it.twitchId == person.twitchId) }
        if (at < 0 && people.size >= MAX_PEOPLE) return null
        val stored = if (at >= 0) person.copy(id = people[at].id) else person
        save(if (at >= 0) people.toMutableList().also { it[at] = stored } else people + stored)
        return stored
    }

    @Synchronized
    override fun identify(id: String, identity: TwitchIdentity) = change(id) { it.identified(identity) }

    @Synchronized
    override fun select(id: String) {
        val person = _all.value.find { it.id == id } ?: return
        prefs.edit().putString(CURRENT, id).putString(LAST, id).apply()
        _current.value = person
    }

    @Synchronized
    override fun remove(id: String) {
        if (_all.value.none { it.id == id }) return
        val edit = prefs.edit()
        if (prefs.getString(CURRENT, null) == id) edit.remove(CURRENT)
        if (prefs.getString(LAST, null) == id) edit.remove(LAST)
        if ((_atStart.value as? AtStart.OpenAs)?.personId == id) {
            edit.remove(AT_START)
            _atStart.value = AtStart.Ask
        }
        edit.apply()
        save(_all.value.filterNot { it.id == id })
        deleteData(id)
    }

    @Synchronized
    override fun setNeedsSignIn(id: String, needs: Boolean) {
        change(id) { it.copy(needsSignIn = needs) }
    }

    @Synchronized
    override fun setAtStart(choice: AtStart) {
        prefs.edit().putString(AT_START, (choice as? AtStart.OpenAs)?.personId ?: "").apply()
        _atStart.value = choice
    }

    private fun change(id: String, to: (Person) -> Person) {
        if (_all.value.any { it.id == id }) save(_all.value.map { if (it.id == id) to(it) else it })
    }

    private fun save(people: List<Person>) {
        prefs.edit().putString(PEOPLE, json.encodeToString(people)).apply()
        _all.value = people
        val currentId = prefs.getString(CURRENT, null)
        _current.value = people.find { it.id == currentId }
    }

    private fun readPeople(): List<Person> =
        prefs.getString(PEOPLE, null)?.let { quietly { json.decodeFromString<List<Person>>(it) } }.orEmpty()

    private companion object {
        const val PEOPLE = "people"
        const val CURRENT = "current"
        const val LAST = "last"
        const val AT_START = "at_start"
    }
}
