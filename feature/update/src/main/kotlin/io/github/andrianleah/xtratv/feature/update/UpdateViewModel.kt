package io.github.andrianleah.xtratv.feature.update

import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.update.ApkInstaller
import io.github.andrianleah.xtratv.core.update.CheckStatus
import io.github.andrianleah.xtratv.core.update.Download
import io.github.andrianleah.xtratv.core.update.InstallResult
import io.github.andrianleah.xtratv.core.update.InstalledVersion
import io.github.andrianleah.xtratv.core.update.Release
import io.github.andrianleah.xtratv.core.update.ReleaseDownloader
import io.github.andrianleah.xtratv.core.update.UpdateChecker
import io.github.andrianleah.xtratv.core.update.Version
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface UpdateUi {
    data class Offer(val release: Release, val installed: Version) : UpdateUi
    data class Downloading(val bytes: Long, val total: Long) : UpdateUi
    data class DownloadFailed(val bytes: Long, val total: Long) : UpdateUi
    data object NeedsPermission : UpdateUi
    data object Installing : UpdateUi
    data object InstallFailed : UpdateUi
}

/**
 * The "Update available" dialog: downloads the offered release and hands it to the system installer. Nothing is
 * downloaded before "Install unknown apps" is allowed; closing the dialog stops a download and deletes its file.
 */
@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val checker: UpdateChecker,
    private val downloader: ReleaseDownloader,
    private val installer: ApkInstaller,
    installed: InstalledVersion,
) : ViewModel() {
    val installedVersion: Version = installed.get()

    /** The release offered; null when the dialog opened with none (it then closes). */
    val release: Release? = (checker.status.value as? CheckStatus.Available)?.release

    private val _ui = MutableStateFlow<UpdateUi>(release?.let { UpdateUi.Offer(it, installedVersion) } ?: UpdateUi.InstallFailed)
    val ui: StateFlow<UpdateUi> = _ui.asStateFlow()
    private var job: Job? = null

    init {
        // The system installer's answer: cancelled goes back to the offer, refused says so.
        viewModelScope.launch {
            installer.outcomes.collect { status ->
                if (_ui.value != UpdateUi.Installing) return@collect
                when (status) {
                    PackageInstaller.STATUS_SUCCESS -> Unit
                    PackageInstaller.STATUS_FAILURE_ABORTED -> release?.let { _ui.value = UpdateUi.Offer(it, installedVersion) }
                    else -> _ui.value = UpdateUi.InstallFailed
                }
            }
        }
    }

    fun update() {
        val release = release ?: return
        if (!installer.canInstall()) {
            _ui.value = UpdateUi.NeedsPermission
            return
        }
        job?.cancel()
        _ui.value = UpdateUi.Downloading(0, release.apkSize)
        job = viewModelScope.launch {
            downloader.download(release).collect { step ->
                when (step) {
                    is Download.Progress -> _ui.value = UpdateUi.Downloading(step.bytes, step.total)
                    is Download.Failed -> _ui.value = UpdateUi.DownloadFailed(step.bytes, step.total)
                    is Download.Done -> {
                        _ui.value = UpdateUi.Installing
                        _ui.value = when (installer.install(step.file)) {
                            InstallResult.Started -> UpdateUi.Installing
                            InstallResult.NeedsPermission -> UpdateUi.NeedsPermission
                            is InstallResult.Failed -> UpdateUi.InstallFailed
                        }
                    }
                }
            }
        }
    }

    fun retry() = update()

    /** "Later": this version is not offered again until the app starts anew. */
    fun later() {
        job?.cancel()
        release?.let { checker.dismiss(it.version) }
    }

    /** Back from the system settings: allowed now, the download starts by itself. */
    fun permissionMayHaveChanged() {
        if (_ui.value == UpdateUi.NeedsPermission && installer.canInstall()) update()
    }

    fun permissionSettings(): Intent? = installer.permissionSettings()

    override fun onCleared() {
        // Closed with Back: as "Later", unless the install is under way.
        if (_ui.value != UpdateUi.Installing) release?.let { checker.dismiss(it.version) }
    }
}
