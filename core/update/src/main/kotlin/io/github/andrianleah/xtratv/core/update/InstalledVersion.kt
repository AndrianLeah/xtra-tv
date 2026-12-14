package io.github.andrianleah.xtratv.core.update

/** The version of the app that is running (its version name, as the release tag gave it). */
fun interface InstalledVersion {
    fun get(): Version
}
