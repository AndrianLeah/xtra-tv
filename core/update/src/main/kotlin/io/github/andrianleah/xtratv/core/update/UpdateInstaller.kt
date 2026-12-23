package io.github.andrianleah.xtratv.core.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import android.util.Log
import io.github.andrianleah.xtratv.core.model.quietly
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

sealed interface InstallResult {
    data object Started : InstallResult
    data object NeedsPermission : InstallResult
    data object Failed : InstallResult
}

/**
 * Hands a downloaded APK to Android's `PackageInstaller`. The system then asks the user to confirm (its own installer
 * screen, opened by [UpdateInstallReceiver]) and checks that the APK is signed with the same key as the app.
 */
class UpdateInstaller(private val context: Context) : ApkInstaller {
    override val outcomes: Flow<InstallOutcome> get() = UpdateInstallReceiver.outcomes

    override fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Copies [apk] into an install session and commits it, off the main thread; the file is deleted either way. */
    override suspend fun install(apk: File): InstallResult = withContext(Dispatchers.IO) { installNow(apk) }

    private fun installNow(apk: File): InstallResult {
        if (!canInstall()) return InstallResult.NeedsPermission
        val installer = context.packageManager.packageInstaller
        var sessionId = -1
        return try {
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setAppPackageName(context.packageName)
                setSize(apk.length())
            }
            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apk.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apk.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val status = Intent(context, UpdateInstallReceiver::class.java).setAction(UpdateInstallReceiver.ACTION)
                // Mutable: the system adds the session's status and, when it must ask the user, its confirmation screen.
                val sender = PendingIntent.getBroadcast(context, sessionId, status, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                session.commit(sender.intentSender)
            }
            InstallResult.Started
        } catch (e: Exception) {
            if (sessionId >= 0) { val _ = quietly { installer.abandonSession(sessionId) } }
            Log.w(UPDATE_LOG, "install not started", e)
            InstallResult.Failed
        } finally {
            apk.delete()
        }
    }

    /** The system screen where "Install unknown apps" is allowed for this app; null where the device has none. */
    override fun permissionSettings(): Intent? =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .takeIf { it.resolveActivity(context.packageManager) != null }
}
