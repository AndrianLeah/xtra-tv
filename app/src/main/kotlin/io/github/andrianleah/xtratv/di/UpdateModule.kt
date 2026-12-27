package io.github.andrianleah.xtratv.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.update.ApkDownloader
import io.github.andrianleah.xtratv.core.update.ApkInstaller
import io.github.andrianleah.xtratv.core.update.GitHubReleases
import io.github.andrianleah.xtratv.core.update.InstalledVersion
import io.github.andrianleah.xtratv.core.update.ReleaseDownloader
import io.github.andrianleah.xtratv.core.update.ReleaseSource
import io.github.andrianleah.xtratv.core.update.UpdateChecker
import io.github.andrianleah.xtratv.core.update.UpdateInstaller
import io.github.andrianleah.xtratv.core.update.Version
import okhttp3.OkHttpClient
import java.io.File
import javax.inject.Singleton

/** The version this APK was built as, as it is written: "0.10.0". */
internal fun versionNameOf(context: Context): String = context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

/** The updater: GitHub's latest release against the version this APK was built as. */
@Module
@InstallIn(SingletonComponent::class)
object UpdateModule {
    @Provides
    fun installed(@ApplicationContext context: Context): InstalledVersion {
        val version = Version.parse(versionNameOf(context)) ?: Version(0, 0, 0)
        return InstalledVersion { version }
    }

    @Provides
    fun releases(http: OkHttpClient, installed: InstalledVersion): ReleaseSource = GitHubReleases(http, appVersion = installed.get().toString())

    @Provides @Singleton
    fun checker(source: ReleaseSource, installed: InstalledVersion): UpdateChecker = UpdateChecker(source, installed)

    /** In the cache: the system may reclaim it, and every start deletes what an earlier run left. */
    @Provides
    fun downloader(http: OkHttpClient, @ApplicationContext context: Context): ReleaseDownloader = ApkDownloader(http, File(context.cacheDir, "update"))

    @Provides
    fun installer(@ApplicationContext context: Context): ApkInstaller = UpdateInstaller(context)
}
