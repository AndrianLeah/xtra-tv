package io.github.andrianleah.xtratv.people

import android.content.Context
import io.github.andrianleah.xtratv.auth.PrefsPersonTokens
import io.github.andrianleah.xtratv.auth.PrefsTokenStore
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.Person
import java.io.File

/**
 * Upgrading from 0.2.x, once: the TV's one sign-in, its settings and resume points become the first person's, with no
 * network and no new sign-in (Twitch is asked who they are at the next start that reaches it). The old settings file
 * stays as the TV's own; the device id stays where it was. Runs before any of these files is opened.
 */
class LegacyMove(private val context: Context, private val people: People, private val newId: () -> String) {
    fun run() {
        if (people.all.value.isNotEmpty()) return
        val legacy = context.getSharedPreferences(LEGACY_AUTH, Context.MODE_PRIVATE)
        if (!PrefsTokenStore.holdsSignIn(legacy)) return
        val id = newId()
        val datastore = File(context.filesDir, "datastore")
        val mine = File(datastore, "people/$id").apply { mkdirs() }
        File(datastore, SETTINGS).takeIf { it.exists() }?.copyTo(File(mine, SETTINGS), overwrite = true)
        File(datastore, POSITIONS).takeIf { it.exists() }?.let { old ->
            old.copyTo(File(mine, POSITIONS), overwrite = true)
            old.delete()
        }
        PrefsTokenStore.move(legacy, context.getSharedPreferences(PrefsPersonTokens.prefsName(id), Context.MODE_PRIVATE))
        people.upsert(Person(id, null, null, null, null))
        people.select(id)
    }

    companion object {
        const val LEGACY_AUTH = "xtratv_auth"
        const val SETTINGS = "settings.preferences_pb"
        const val POSITIONS = "vod_positions.preferences_pb"
    }
}
