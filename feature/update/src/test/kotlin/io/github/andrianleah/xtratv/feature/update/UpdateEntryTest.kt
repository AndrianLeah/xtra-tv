package io.github.andrianleah.xtratv.feature.update

import io.github.andrianleah.xtratv.core.navigation.AppStartScope
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.UpdateRoute
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.update.UpdateChecker
import io.github.andrianleah.xtratv.core.update.Version
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdateEntryTest {
    private class Offers : AppStartScope {
        val offered = mutableListOf<Route>()
        var wanted: () -> Boolean = { false }
        override suspend fun offer(route: Route, wanted: () -> Boolean) { offered += route; this.wanted = wanted }
    }

    private fun start(entry: UpdateEntry, scope: AppStartScope) = runTest { with(entry) { scope.onAppStart() } }

    @Test
    fun aNewerReleaseIsOfferedAtStart() {
        val downloader = FakeDownloader()
        val offers = Offers()
        start(UpdateEntry(UpdateChecker({ newer }, { Version(0, 3, 2) }), MemorySettingsStore(), downloader), offers)
        assertEquals(listOf<Route>(UpdateRoute), offers.offered)
        assertEquals(1, downloader.cleaned)
    }

    @Test
    fun autoCheckOffSkipsTheLaunchCheck() {
        var asked = 0
        val store = MemorySettingsStore()
        kotlinx.coroutines.runBlocking { store.set(UpdateSettings.auto, false) }
        val offers = Offers()
        start(UpdateEntry(UpdateChecker({ asked++; newer }, { Version(0, 3, 2) }), store, FakeDownloader()), offers)
        assertEquals(0, asked)
        assertEquals(emptyList<Route>(), offers.offered)
    }

    @Test
    fun aVersionPutOffMeanwhileIsNoLongerWanted() {
        val checker = UpdateChecker({ newer }, { Version(0, 3, 2) })
        val offers = Offers()
        start(UpdateEntry(checker, MemorySettingsStore(), FakeDownloader()), offers)
        assertEquals(true, offers.wanted())
        checker.dismiss(newer.version)
        assertEquals(false, offers.wanted())
    }
}
