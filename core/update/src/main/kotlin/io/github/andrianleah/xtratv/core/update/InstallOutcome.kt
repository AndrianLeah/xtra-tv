package io.github.andrianleah.xtratv.core.update

import android.content.pm.PackageInstaller

/** How an install Android had started ended. */
sealed interface InstallOutcome {
    data object Installed : InstallOutcome

    /** Refused on the system's own installer screen. */
    data object Cancelled : InstallOutcome
    data class Failed(val reason: String) : InstallOutcome
}

/** The end `PackageInstaller` gives as [status], with its own [message] for a failure. */
internal fun installOutcome(status: Int, message: String?): InstallOutcome = when (status) {
    PackageInstaller.STATUS_SUCCESS -> InstallOutcome.Installed
    PackageInstaller.STATUS_FAILURE_ABORTED -> InstallOutcome.Cancelled
    else -> InstallOutcome.Failed("status $status, ${message ?: "no message"}")
}

/** The logcat tag of the updates: why an install failed is only written there. */
internal const val UPDATE_LOG = "XtraTvUpdate"
