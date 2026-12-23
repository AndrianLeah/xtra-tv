package io.github.andrianleah.xtratv.feature.update

import io.github.andrianleah.xtratv.core.update.Download
import io.github.andrianleah.xtratv.core.update.InstallOutcome
import io.github.andrianleah.xtratv.core.update.InstallResult
import io.github.andrianleah.xtratv.core.update.UpdateChecker
import io.github.andrianleah.xtratv.core.update.Version
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val installed = Version(0, 3, 2)
    private val checker = UpdateChecker({ newer }, { installed }, clock = { 0L })

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private suspend fun viewModel(downloader: FakeDownloader = FakeDownloader(), installer: FakeInstaller = FakeInstaller()): UpdateViewModel {
        checker.check()
        return UpdateViewModel(checker, downloader, installer, { installed })
    }

    @Test
    fun updateDownloadsThenInstalls() = runTest(dispatcher) {
        val installer = FakeInstaller()
        val vm = viewModel(installer = installer)
        assertEquals(UpdateUi.Offer, vm.ui.value)

        vm.update()
        runCurrent()

        assertEquals(UpdateUi.Installing, vm.ui.value)
        assertEquals(1, installer.installed.size)
    }

    /** Review Focus 3. */
    @Test
    fun failedDownloadOffersTryAgain() = runTest(dispatcher) {
        val downloader = FakeDownloader(listOf(Download.Progress(9_856_614, 16_357_785), Download.Failed(9_856_614, 16_357_785)))
        val vm = viewModel(downloader = downloader)
        vm.update()
        runCurrent()
        assertEquals(UpdateUi.DownloadFailed(9_856_614, 16_357_785), vm.ui.value)

        downloader.steps = listOf(Download.Done(java.io.File("xtra-tv-0.4.0.apk")))
        vm.retry()
        runCurrent()
        assertEquals(2, downloader.downloads)
        assertEquals(UpdateUi.Installing, vm.ui.value)
    }

    /** Review Focus 4: without the permission nothing is downloaded, and the dialog says how to allow it. */
    @Test
    fun missingPermissionSaysHowToAllowIt() = runTest(dispatcher) {
        val downloader = FakeDownloader()
        val installer = FakeInstaller(allowed = false)
        val vm = viewModel(downloader, installer)
        vm.update()
        runCurrent()
        assertEquals(UpdateUi.NeedsPermission, vm.ui.value)
        assertEquals(0, downloader.downloads)

        // Allowed in the system settings, then back to the dialog: the download starts by itself.
        installer.allowed = true
        vm.permissionMayHaveChanged()
        runCurrent()
        assertEquals(UpdateUi.Installing, vm.ui.value)
    }

    @Test
    fun laterDismissesTheVersion() = runTest(dispatcher) {
        val vm = viewModel()
        vm.later()
        assertNull(checker.offered())
    }

    /** Back out of the system installer: the offer shows again instead of "Installing" for ever. */
    @Test
    fun cancelledInstallGoesBackToTheOffer() = runTest(dispatcher) {
        val installer = FakeInstaller()
        val vm = viewModel(installer = installer)
        runCurrent()
        vm.update()
        runCurrent()
        installer.outcomes.tryEmit(InstallOutcome.Cancelled)
        runCurrent()
        assertEquals(UpdateUi.Offer, vm.ui.value)

        installer.result = InstallResult.Failed
        vm.update()
        runCurrent()
        assertEquals(UpdateUi.InstallFailed, vm.ui.value)
    }

    @Test
    fun anInstallAndroidRefusesFails() = runTest(dispatcher) {
        val installer = FakeInstaller()
        val vm = viewModel(installer = installer)
        vm.update()
        runCurrent()

        installer.outcomes.tryEmit(InstallOutcome.Failed("status 5, INSTALL_FAILED_UPDATE_INCOMPATIBLE"))
        runCurrent()

        assertEquals(UpdateUi.InstallFailed, vm.ui.value)
    }

    /** Opened with nothing newer known (the app came back after Android closed it): it is no failed install. */
    @Test
    fun noReleaseIsNoFailure() = runTest(dispatcher) {
        val vm = UpdateViewModel(UpdateChecker({ newer }, { installed }), FakeDownloader(), FakeInstaller(), { installed })
        assertEquals(UpdateUi.NoRelease, vm.ui.value)
        assertNull(vm.release)
    }
}
