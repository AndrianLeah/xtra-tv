package com.github.andreyasadchy.xtra.player.hls

import android.util.Log

/** One line per splicing event, so a session's ad handling can be read back from logcat (tag `XtraTvAd`). */
fun interface AdLog {
    fun event(name: String, fields: Map<String, Any?>)

    companion object {
        val Logcat = AdLog { name, fields ->
            Log.i("XtraTvAd", buildString {
                append("event=").append(name)
                fields.forEach { (key, value) -> append(' ').append(key).append('=').append(value) }
            })
        }
        val None = AdLog { _, _ -> }
    }
}
