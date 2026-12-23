package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.accounts.AtStart
import io.github.andrianleah.xtratv.core.accounts.MAX_PEOPLE
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.accounts.identified
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import kotlinx.coroutines.flow.MutableStateFlow

/** The people on the TV, in memory, as PrefsPeople keeps them. */
internal class FakePeople(vararg start: Person) : People {
    override val all = MutableStateFlow(start.toList())
    override val current = MutableStateFlow<Person?>(null)
    override val atStart = MutableStateFlow<AtStart>(AtStart.Ask)
    override var lastWatched: String? = null
    val removed = mutableListOf<String>()

    override fun upsert(person: Person): Person? {
        val at = all.value.indexOfFirst { it.id == person.id || (person.twitchId != null && it.twitchId == person.twitchId) }
        if (at < 0 && all.value.size >= MAX_PEOPLE) return null
        val stored = if (at >= 0) person.copy(id = all.value[at].id) else person
        all.value = if (at >= 0) all.value.toMutableList().also { it[at] = stored } else all.value + stored
        return stored
    }

    override fun identify(id: String, identity: TwitchIdentity) {
        all.value = all.value.map { if (it.id == id) it.identified(identity) else it }
    }

    override fun select(id: String) {
        current.value = all.value.find { it.id == id }
        lastWatched = id
    }

    override fun remove(id: String) {
        removed += id
        all.value = all.value.filterNot { it.id == id }
        if (current.value?.id == id) current.value = null
        if (lastWatched == id) lastWatched = null
        if ((atStart.value as? AtStart.OpenAs)?.personId == id) atStart.value = AtStart.Ask
    }

    override fun setNeedsSignIn(id: String, needs: Boolean) {
        all.value = all.value.map { if (it.id == id) it.copy(needsSignIn = needs) else it }
    }

    override fun setAtStart(choice: AtStart) {
        atStart.value = choice
    }
}
