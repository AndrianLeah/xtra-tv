package io.github.andrianleah.xtratv.feature.search

import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.ScopedSettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingScope
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentSearchesTest {
    @Test
    fun aSearchIsRememberedOnce() {
        assertEquals(listOf("Minecraft", "chess"), listOf("chess", "minecraft").remembering("Minecraft"))
    }

    @Test
    fun theNinthPushesOutTheOldest() {
        val eight = (1..8).map { "q$it" }.reversed()
        val after = eight.remembering("q9")
        assertEquals(8, after.size)
        assertEquals("q9", after.first())
        assertEquals(false, "q1" in after)
    }

    @Test
    fun aBlankSearchIsNotRemembered() {
        assertEquals(listOf("a"), listOf("a").remembering("   "))
        assertEquals(listOf("a"), listOf("a").remembering("\n"))
    }

    @Test
    fun aSearchIsTrimmedAndKeepsNoLineBreak() {
        assertEquals(listOf("a b"), emptyList<String>().remembering("  a\nb \n"))
    }

    @Test
    fun aSearchKeepsItsCommas() {
        val saved = RecentSearchesSetting.encode(listOf("x").remembering("a, “b”"))
        assertEquals(listOf("a, “b”", "x"), RecentSearchesSetting.decode(saved))
        assertEquals(emptyList<String>(), RecentSearchesSetting.decode(""))
    }

    /** What is on the TVs: a change here loses the saved searches. */
    @Test
    fun theKeyAndTheTextSavedNeverChange() {
        assertEquals("recent_searches", RecentSearchesSetting.key)
        assertEquals(SettingScope.Person, RecentSearchesSetting.scope)
        assertEquals("lirik\nchess", RecentSearchesSetting.encode(listOf("lirik", "chess")))
        assertEquals(listOf("lirik", "chess"), RecentSearchesSetting.decode("lirik\nchess"))
    }

    @Test
    fun recentSearchesArePerPerson() = runTest {
        val a = MemorySettingsStore()
        val b = MemorySettingsStore()
        val person = MutableStateFlow<SettingsStore?>(a)
        val store = ScopedSettingsStore(MemorySettingsStore(), person)

        store.set(RecentSearchesSetting, listOf("lirik"))
        person.value = b
        assertEquals(emptyList<String>(), store.flow(RecentSearchesSetting).first())

        person.value = a
        assertEquals(listOf("lirik"), store.flow(RecentSearchesSetting).first())
    }
}
