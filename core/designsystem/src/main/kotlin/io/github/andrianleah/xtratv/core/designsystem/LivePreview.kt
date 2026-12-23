package io.github.andrianleah.xtratv.core.designsystem

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import kotlinx.coroutines.delay

/**
 * The still picture of a live stream, at [url]: Twitch puts a new one at the same address every few minutes, so it is
 * remembered for that long and then asked for again, on a page left open too. The last one that loaded is shown until the
 * new one is there, and stays when the new one does not load. In memory only: on the disk it would take the room of the
 * pictures that last.
 */
@Composable
internal fun LivePreview(url: String, modifier: Modifier = Modifier, nowMs: () -> Long = System::currentTimeMillis) {
    val context = LocalPlatformContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var key by remember(url) { mutableStateOf(previewKey(url, nowMs())) }
    // Wakes when the picture's time is over, and when the page shows again: the TV may have slept, and the wait with it.
    LaunchedEffect(lifecycle, url) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                key = previewKey(url, nowMs())
                delay(PREVIEW_MS - nowMs() % PREVIEW_MS)
            }
        }
    }
    // The last picture that loaded, held here too: while another app is in front, Android may have the image loader forget
    // every picture. Not a state: only a request reads it.
    val last = remember(url) { arrayOf(lastLoaded[url]?.let { SingletonImageLoader.get(context).memoryCache?.get(it)?.image }) }
    val request = remember(context, key) {
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey(key)
            .placeholder { last[0] }
            .error { last[0] }
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
    }
    AsyncImage(
        request, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop,
        onSuccess = { loaded ->
            last[0] = loaded.result.image
            val new = loaded.result.memoryCacheKey ?: return@AsyncImage
            // The picture before it is of no more use: the cache keeps one for each address.
            lastLoaded.put(url, new)?.takeIf { it != new }?.let { SingletonImageLoader.get(context).memoryCache?.remove(it) }
        },
    )
}

/** What the preview at [url] is remembered by at [nowMs]: the same for [PREVIEW_MS], then another. */
internal fun previewKey(url: String, nowMs: Long): String = "$url@${nowMs / PREVIEW_MS}"

private const val PREVIEW_MS = 5 * 60_000L

/**
 * What the last preview that loaded from each address is remembered by, for more addresses than the image loader has room
 * for. Only the names: the pictures stay in its memory cache, which drops them when it needs the room. Kept here
 * because that cache can only list all its names at once, those of a whole chat's emotes too, and every card would ask.
 */
private val lastLoaded = LruCache<String, MemoryCache.Key>(300)
