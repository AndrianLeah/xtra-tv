package io.github.andrianleah.xtratv

import android.app.Application
import android.content.Context
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import io.github.andrianleah.xtratv.core.report.Reports
import io.github.andrianleah.xtratv.core.report.RunWatch
import io.github.andrianleah.xtratv.core.report.watchRun
import io.github.andrianleah.xtratv.di.versionNameOf
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class XtraTvApp : Application(), SingletonImageLoader.Factory {
    @Inject lateinit var http: Lazy<OkHttpClient>
    @Inject lateinit var reports: Lazy<Reports>

    /** How this run goes, for the next to tell. */
    lateinit var run: RunWatch
        private set

    /** Before all else, so that an error in what starts Xtra TV is written down too. */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        run = watchRun(this, versionNameOf(base))
    }

    override fun onCreate() {
        super.onCreate()
        if (run.lastMayHaveCrashed) reports.get() // It looks by itself, also at a start that shows no report.
    }

    /**
     * Animated WebP and GIF for emotes, with a memory cache capped for the Shield's 2 GB. Pictures use the app's
     * connections, but wait in a queue of their own: a chat full of emotes never holds up a request.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { http.get().newBuilder().dispatcher(Dispatcher()).build() }))
            if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
        }
        .memoryCache { MemoryCache.Builder().maxSizeBytes(48L * 1024 * 1024).build() }
        .build()
}
