package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.CachePolicy
import coil3.request.ImageRequest

/**
 * The still picture of a live stream, at [url]: Twitch puts a new one at the same address every few minutes, so it is
 * remembered for that long and then asked for again, with the last one shown until the new one is there. In memory only:
 * on the disk it would take the room of the pictures that last.
 */
@Composable
internal fun LivePreview(url: String, modifier: Modifier = Modifier, nowMs: () -> Long = System::currentTimeMillis) {
    val context = LocalPlatformContext.current
    val now = nowMs()
    val key = previewKey(url, now)
    val request = remember(context, key) {
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey(key)
            .placeholderMemoryCacheKey(previewKey(url, now - PREVIEW_MS))
            .diskCachePolicy(CachePolicy.DISABLED)
            .build()
    }
    AsyncImage(request, contentDescription = null, modifier = modifier, contentScale = ContentScale.Crop)
}

/** What the preview at [url] is remembered by at [nowMs]: the same for [PREVIEW_MS], then another. */
internal fun previewKey(url: String, nowMs: Long): String = "$url@${nowMs / PREVIEW_MS}"

private const val PREVIEW_MS = 5 * 60_000L
