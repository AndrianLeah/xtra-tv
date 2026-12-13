package io.github.andrianleah.xtratv.debug

import android.content.Context
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.player.hls.AdLog
import com.github.andreyasadchy.xtra.player.hls.CandidateMasterSource
import io.github.andrianleah.xtratv.core.twitch.DeviceCodeAuth
import io.github.andrianleah.xtratv.core.twitch.GqlClient
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.StreamSource
import okhttp3.OkHttpClient
import kotlin.random.Random

/** Manual wiring for the playback spike; Plan 2 replaces it with Hilt. */
class AppGraph(context: Context) {
    val http: OkHttpClient = OkHttpClient()
    private val prefs = context.getSharedPreferences("xtratv_auth", Context.MODE_PRIVATE)
    private val deviceId: String = prefs.getString(DEVICE_ID, null)
        ?: (1..32).map { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("").also { prefs.edit { putString(DEVICE_ID, it) } }
    val auth = DeviceCodeAuth(http)
    val tokens = PrefsTokenProvider(prefs, auth::refresh)
    val gql = GqlClient(http, tokens, deviceId)
    val streams = StreamSource(gql, http)
    val candidates = CandidateMasterSource { channel, type, candidateDeviceId ->
        when (val result = streams.resolveAnonymously(channel, type, candidateDeviceId)) {
            is MasterResult.Ready -> result.url
            else -> null.also {
                AdLog.Logcat.event("candidate_master_failed", mapOf("channel" to channel, "playerType" to type, "result" to result))
            }
        }
    }

    private companion object {
        const val DEVICE_ID = "device_id"
    }
}
