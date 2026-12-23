package io.github.andrianleah.xtratv.core.update

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class UpdateInstallerTest {
    private val context: Application = ApplicationProvider.getApplicationContext()
    private fun apk() = context.cacheDir.resolve("xtra-tv-0.4.0.apk").apply { writeBytes(ByteArray(4_096) { 1 }) }

    /** Review Focus 4: without "Install unknown apps" for Xtra TV, nothing is started and the user is told. */
    @Test
    fun withoutPermissionNothingIsInstalled() {
        shadowOf(context.packageManager).setCanRequestPackageInstalls(false)
        assertEquals(InstallResult.NeedsPermission, runBlocking { UpdateInstaller(context).install(apk()) })
        assertEquals(0, context.packageManager.packageInstaller.allSessions.size)
    }

    @Test
    fun apkGoesIntoACommittedSession() {
        shadowOf(context.packageManager).setCanRequestPackageInstalls(true)
        val file = apk()

        assertEquals(InstallResult.Started, runBlocking { UpdateInstaller(context).install(file) })

        val sessions = context.packageManager.packageInstaller.allSessions
        assertEquals(1, sessions.size)
        assertEquals(context.packageName, sessions.single().appPackageName)
        assertFalse("the APK is deleted once copied into the session", file.exists())
    }

    /** Why an install failed is for the log: the dialog only says that it did. */
    @Test
    fun theEndOfAnInstallIsPublishedAndAFailureLogged() = runTest(UnconfinedTestDispatcher()) {
        val ends = mutableListOf<InstallOutcome>()
        backgroundScope.launch { UpdateInstaller(context).outcomes.toList(ends) }

        end(PackageInstaller.STATUS_SUCCESS)
        end(PackageInstaller.STATUS_FAILURE_ABORTED)
        end(PackageInstaller.STATUS_FAILURE_CONFLICT, "INSTALL_FAILED_UPDATE_INCOMPATIBLE")

        val reason = "status 5, INSTALL_FAILED_UPDATE_INCOMPATIBLE"
        assertEquals(listOf(InstallOutcome.Installed, InstallOutcome.Cancelled, InstallOutcome.Failed(reason)), ends)
        assertEquals(listOf("install failed: $reason"), ShadowLog.getLogsForTag("XtraTvUpdate").map { it.msg })
    }

    private fun end(status: Int, message: String? = null) = UpdateInstallReceiver().onReceive(
        context,
        Intent(UpdateInstallReceiver.ACTION).putExtra(PackageInstaller.EXTRA_STATUS, status).putExtra(PackageInstaller.EXTRA_STATUS_MESSAGE, message),
    )

    /** The system asks the user: its confirmation screen is the "system installer" of the spec. */
    @Test
    fun pendingUserActionOpensTheSystemInstaller() {
        val confirm = Intent("android.content.pm.action.CONFIRM_INSTALL")
        val status = Intent(UpdateInstallReceiver.ACTION)
            .putExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_PENDING_USER_ACTION)
            .putExtra(Intent.EXTRA_INTENT, confirm)

        UpdateInstallReceiver().onReceive(context, status)

        val started = shadowOf(context).nextStartedActivity
        assertEquals("android.content.pm.action.CONFIRM_INSTALL", started.action)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, started.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
