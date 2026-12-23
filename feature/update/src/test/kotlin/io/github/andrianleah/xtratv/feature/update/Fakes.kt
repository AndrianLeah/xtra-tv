package io.github.andrianleah.xtratv.feature.update

import android.content.Intent
import io.github.andrianleah.xtratv.core.update.ApkInstaller
import io.github.andrianleah.xtratv.core.update.Download
import io.github.andrianleah.xtratv.core.update.InstallOutcome
import io.github.andrianleah.xtratv.core.update.InstallResult
import io.github.andrianleah.xtratv.core.update.Release
import io.github.andrianleah.xtratv.core.update.ReleaseDownloader
import io.github.andrianleah.xtratv.core.update.Version
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import java.io.File

internal val newer = Release(Version(0, 4, 0), listOf("Chat beside the video is now the default", "7TV zero-width emotes", "Faster start on followed channels"), "https://github.test/xtra-tv-0.4.0.apk", 16_357_785)

internal class FakeDownloader(var steps: List<Download> = listOf(Download.Progress(9_856_614, 16_357_785), Download.Done(File("xtra-tv-0.4.0.apk")))) : ReleaseDownloader {
    var downloads = 0
    var cleaned = 0
    override fun download(release: Release): Flow<Download> { downloads++; return flowOf(*steps.toTypedArray()) }
    override fun clean() { cleaned++ }
}

internal class FakeInstaller(var allowed: Boolean = true, var result: InstallResult = InstallResult.Started) : ApkInstaller {
    val installed = mutableListOf<File>()
    override val outcomes = MutableSharedFlow<InstallOutcome>(extraBufferCapacity = 4)
    override fun canInstall() = allowed
    override suspend fun install(apk: File): InstallResult { installed += apk; return result }
    override fun permissionSettings(): Intent? = null
}
