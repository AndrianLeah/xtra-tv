package io.github.andrianleah.xtratv

import android.app.Application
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
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class XtraTvApp : Application(), SingletonImageLoader.Factory {
    @Inject lateinit var http: Lazy<OkHttpClient>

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
