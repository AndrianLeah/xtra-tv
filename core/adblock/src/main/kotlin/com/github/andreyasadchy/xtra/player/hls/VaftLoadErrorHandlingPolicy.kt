package com.github.andreyasadchy.xtra.player.hls

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * Keeps a live source alive while [ControlledVaftPlaylist] waits for an ad-free copy: retries every 200 ms
 * instead of failing after a few attempts. From thiscallnet's `ui/player/StreamHlsMediaSourceFactory.kt` (2da1fc4da).
 */
@UnstableApi
class VaftLoadErrorHandlingPolicy(
    private val delegate: LoadErrorHandlingPolicy = DefaultLoadErrorHandlingPolicy(6),
) : LoadErrorHandlingPolicy by delegate {
    override fun getMinimumLoadableRetryCount(dataType: Int): Int =
        maxOf(100, delegate.getMinimumLoadableRetryCount(dataType))

    override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long = when {
        info.exception is ControlledVaftPlaylist.WaitingForVerifiedMediaException -> 200L
        info.errorCount > delegate.getMinimumLoadableRetryCount(info.mediaLoadData.dataType) -> C.TIME_UNSET
        else -> delegate.getRetryDelayMsFor(info)
    }
}
