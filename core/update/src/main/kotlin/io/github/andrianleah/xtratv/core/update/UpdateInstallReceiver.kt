package io.github.andrianleah.xtratv.core.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * The install session's status. When the system needs the user's OK it opens its installer screen; every other
 * status (installed, refused, cancelled) is published in [outcomes] for the update dialog.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                } ?: return
                context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            else -> _outcomes.tryEmit(status)
        }
    }

    companion object {
        const val ACTION = "io.github.andrianleah.xtratv.core.update.INSTALL_STATUS"
        private val _outcomes = MutableSharedFlow<Int>(extraBufferCapacity = 4)

        /** `PackageInstaller.STATUS_*` of finished sessions: success, or why not. */
        val outcomes: SharedFlow<Int> = _outcomes.asSharedFlow()
    }
}
