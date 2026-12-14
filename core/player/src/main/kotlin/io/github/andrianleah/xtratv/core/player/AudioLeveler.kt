package io.github.andrianleah.xtratv.core.player

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi

/** Levels the loudness of what plays on an audio session, so quiet and loud streams sound alike. */
fun interface AudioLeveler {
    /** Starts levelling [audioSessionId]; closing stops it. */
    fun attach(audioSessionId: Int): AutoCloseable
}

/**
 * Android's dynamics processing on the player's own audio session (Android 9 and later; earlier, nothing): one
 * compressor band over the whole range brings loud streams down and, with its gain, quiet ones up; the limiter keeps
 * peaks under full scale. No second decoder and no copy of the audio.
 */
class DynamicsLeveler : AudioLeveler {
    override fun attach(audioSessionId: Int): AutoCloseable {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return AutoCloseable {}
        val effect = try {
            DynamicsProcessing(0, audioSessionId, config()).apply { enabled = true }
        } catch (e: RuntimeException) {
            Log.w("XtraTvLevel", "no dynamics processing on this device: $e")
            return AutoCloseable {}
        }
        return AutoCloseable { effect.release() }
    }

    companion object {
        /** Starting values, tuned by ear on the Shield (Plan 9, Task 12). */
        @RequiresApi(Build.VERSION_CODES.P)
        internal fun config(): DynamicsProcessing.Config {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, CHANNELS,
                false, 0, true, 1, false, 0, true,
            ).build()
            config.setMbcBandAllChannelsTo(
                0,
                DynamicsProcessing.MbcBand(
                    true, 20_000f, 10f, 200f, 3f, -24f, 6f, -90f, 1f, 0f, 6f,
                ),
            )
            config.setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -1f, 0f))
            return config
        }

        private const val CHANNELS = 2
    }
}
