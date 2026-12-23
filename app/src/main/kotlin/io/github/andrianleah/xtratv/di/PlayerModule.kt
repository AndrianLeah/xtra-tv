package io.github.andrianleah.xtratv.di

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.github.andreyasadchy.xtra.player.hls.AdLog
import com.github.andreyasadchy.xtra.player.hls.CandidateMasterSource
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.player.CurrentResumePositions
import io.github.andrianleah.xtratv.core.player.LivePlayer
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.player.deviceDecoders
import io.github.andrianleah.xtratv.core.player.supportedCodecs
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.PlaylistProxies
import io.github.andrianleah.xtratv.core.twitch.StreamSource
import io.github.andrianleah.xtratv.core.twitch.outcome
import io.github.andrianleah.xtratv.people.PersonData
import okhttp3.OkHttpClient
import javax.inject.Qualifier
import javax.inject.Singleton

/** The codecs this TV plays, as usher takes them (`supportedCodecs`). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PlayableCodecs

@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {
    @Provides @Singleton @PlayableCodecs
    fun playableCodecs(): String = supportedCodecs(deviceDecoders())

    /** The playlist proxies, asked for the same codecs as Twitch (`StreamSource`). */
    @Provides @Singleton
    fun proxies(@PlayableCodecs codecs: String): PlaylistProxies = PlaylistProxies(codecs = codecs)

    /**
     * Ad-free copies, requested anonymously as the splicer's per-playback device id (thiscallnet's rule). A proxy is
     * sent the channel name only: no Twitch request, no token, no device id.
     */
    @Provides @Singleton
    fun candidates(streams: StreamSource, proxies: PlaylistProxies): CandidateMasterSource = CandidateMasterSource { channel, type, deviceId ->
        proxies.masterUrl(type, channel)?.let { return@CandidateMasterSource it }
        when (val result = streams.resolveAnonymously(channel, type, deviceId)) {
            is MasterResult.Ready -> result.url
            else -> null.also {
                AdLog.Logcat.event("candidate_master_failed", mapOf("channel" to channel, "playerType" to type, "result" to result.outcome()))
            }
        }
    }

    /** Ad-handling events in logcat (tag `XtraTvAd`), read back in device checks. */
    @Provides
    fun adLog(): AdLog = AdLog.Logcat

    /** One player, so one video decoder, for the whole app. */
    @OptIn(UnstableApi::class)
    @Provides @Singleton
    fun livePlayer(@ApplicationContext context: Context, http: OkHttpClient, candidates: CandidateMasterSource, proxies: PlaylistProxies): LivePlayer =
        LivePlayer(context, http, candidates, proxyTypes = proxies.types)

    @OptIn(UnstableApi::class)
    @Provides
    fun liveStreamPlayer(player: LivePlayer): LiveStreamPlayer = player

    /** The resume points of the person watching (Plan 8), in their own folder ([PersonData]). */
    @Provides @Singleton
    fun resumePositions(person: PersonData): ResumePositions = CurrentResumePositions(person.positions)
}
