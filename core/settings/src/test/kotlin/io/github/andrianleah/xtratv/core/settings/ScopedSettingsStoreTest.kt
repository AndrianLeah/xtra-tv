package io.github.andrianleah.xtratv.core.settings

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Plan 8: every setting is a person's, except the TV's own (the automatic update switch). */
class ScopedSettingsStoreTest {
    private val chat = SwitchSetting("chat.shown", 0, true)
    private val updates = SwitchSetting("update.auto", 0, true, scope = SettingScope.Device)
    private val a = MemorySettingsStore()
    private val b = MemorySettingsStore()
    private val tv = MemorySettingsStore()
    private val person = MutableStateFlow<SettingsStore?>(a)
    private val store = ScopedSettingsStore(tv, person)

    @Test
    fun personSettingsFollowTheCurrentPerson() = runTest {
        store.set(chat, false)
        assertEquals(false, store.flow(chat).first())

        person.value = b
        assertEquals(true, store.flow(chat).first())

        person.value = a
        assertEquals(false, store.flow(chat).first())
    }

    @Test
    fun deviceSettingsStayAcrossASwitch() = runTest {
        store.set(updates, false)

        person.value = b

        assertEquals(false, store.flow(updates).first())
        assertEquals(false, tv.flow(updates).first())
        assertEquals(true, a.flow(updates).first())
    }

    @Test
    fun withNobodyTheDefaultsShow() = runTest {
        person.value = null

        store.set(chat, false)

        assertEquals(true, store.flow(chat).first())
        assertEquals(true, a.flow(chat).first())
    }
}
