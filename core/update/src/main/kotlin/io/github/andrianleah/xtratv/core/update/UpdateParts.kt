package io.github.andrianleah.xtratv.core.update

import android.content.Intent
import kotlinx.coroutines.flow.Flow
import java.io.File

/** Downloads a release's APK ([ApkDownloader] is the real one). */
interface ReleaseDownloader {
    fun download(release: Release): Flow<Download>

    /** Deletes APKs an earlier run left behind. */
    fun clean()
}

/** Installs a downloaded APK ([UpdateInstaller] is the real one). */
interface ApkInstaller {
    /** How the installs [install] started ended. */
    val outcomes: Flow<InstallOutcome>

    fun canInstall(): Boolean

    suspend fun install(apk: File): InstallResult

    fun permissionSettings(): Intent?
}
