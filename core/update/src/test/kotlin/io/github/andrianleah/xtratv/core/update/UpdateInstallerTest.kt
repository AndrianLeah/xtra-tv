package io.github.andrianleah.xtratv.core.update

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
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
