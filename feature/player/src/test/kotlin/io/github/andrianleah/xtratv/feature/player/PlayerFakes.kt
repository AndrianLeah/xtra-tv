package io.github.andrianleah.xtratv.feature.player

import androidx.media3.common.Player
import io.github.andrianleah.xtratv.core.chat.ChatEvent
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.RecordingLookup
import io.github.andrianleah.xtratv.core.twitch.TwitchPosition
import io.github.andrianleah.xtratv.core.twitch.ViewingHistorySource
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlin.coroutines.EmptyCoroutineContext

/** [recordsQuality] off keeps [selectQuality] out of [calls], for a test that asserts the whole list of calls on a screen that always selects Auto. */
internal class FakePlayer(private val recordsQuality: Boolean = true) : LiveStreamPlayer {
    val played = mutableListOf<Pair<String, String>>()
    val calls = mutableListOf<String>()
    var behind = 0L
    var position = 0L
    var duration = 0L
    override val adState = MutableStateFlow<AdState>(AdState.Clean)
    override val qualities = MutableStateFlow<List<Quality>>(emptyList())
    override val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Read once each time a screen is composed: how often it is drawn again. */
    var composed = 0
    override val mediaPlayer: Player? get() = null.also { composed++ }
    override val playingQuality = MutableStateFlow<Quality?>(null)

    /** As the real player: a new source has no tracks yet, no ad known, and plays at normal speed; [renditions] are the ones it then finds. */
    private fun starts(call: String) {
        calls += call
        speed.value = 1f
        adState.value = AdState.Clean
        playingQuality.value = null
        pause(false)
        qualities.value = emptyList()
        qualities.value = renditions
    }

    var renditions = emptyList<Quality>()
    override fun play(channel: String, masterUrl: String) { played += channel to masterUrl; starts("play") }
    override fun useProxies(on: Boolean) { calls += "proxies:$on" }
    var stops = 0
    /** As the real player: emptied, so nothing of the stream is left to show or to start again. */
    override fun stop() {
        stops++
        starts("stop")
        qualities.value = emptyList()
        moving.value = false
        position = 0
        duration = 0
    }
    override fun selectQuality(quality: Quality?) { if (recordsQuality) calls += "quality:$quality" }
    override val paused = MutableStateFlow(false)
    /** Playing unless paused; a test sets it false alone for a video that waits for data. */
    override val moving = MutableStateFlow(true)
    override val speed = MutableStateFlow(1f)
    override fun setSpeed(speed: Float) { this.speed.value = speed }
    override fun playVod(url: String, startMs: Long) { starts("vod:$url@$startMs"); position = startMs }
    override fun playClip(url: String) { starts("clip:$url"); position = 0 }
    override fun playRecording(url: String, behindLiveMs: Long) { starts("rec:$url@$behindLiveMs") }
    override fun behindLiveMs() = behind
    override fun positionMs() = position
    override fun durationMs() = duration
    override fun seekBy(deltaMs: Long) { calls += "seek:$deltaMs"; position += deltaMs }
    override fun seekTo(ms: Long) { calls += "seekTo:$ms"; position = ms }
    override fun togglePause() = pause(!paused.value)

    /** Paused or not, as by the remote's media key: a paused video does not move, as with Media3. */
    fun pause(on: Boolean) {
        paused.value = on
        moving.value = !on
    }

    val recordings get() = calls.filter { it.startsWith("rec:") }
    val vods get() = calls.filter { it.startsWith("vod:") }
    val clips get() = calls.filter { it.startsWith("clip:") }
}

/** The recording lookup's answers, in turn; the last one repeats. */
internal class FakeRecordings(vararg answers: Recording) : RecordingLookup {
    private val queue = ArrayDeque(answers.toList())
    var calls = 0
    override suspend fun find(login: String): Recording {
        calls++
        return if (queue.size > 1) queue.removeFirst() else queue.first()
    }
}

internal class FakeResolver(vararg answers: MasterResult) : MasterResolver {
    val queue = ArrayDeque(answers.toList())
    var calls = 0
    override suspend fun resolve(login: String, playerType: String): MasterResult { calls++; return queue.removeFirst() }
}

/** Twitch's follow answers: [status] for the stream's channel, [answer] to a follow or an unfollow, and what was asked, in order. */
internal class FakeFollows(
    var status: FollowStatus? = FollowStatus("42", own = false, followed = false),
    private val answer: suspend () -> Boolean = { true },
) : FollowSource {
    val asked = mutableListOf<String>()
    override suspend fun followStatus(name: String): FollowStatus? { asked += "status $name"; return status }
    override suspend fun follow(id: String): Boolean { asked += "follow $id"; return answer() }
    override suspend fun unfollow(id: String): Boolean { asked += "unfollow $id"; return answer() }
}

/** Twitch's viewing history: [position] for any video (a throw when [fails]), and the saves it took, in order. */
internal class FakeHistory(var position: TwitchPosition? = null, var fails: Boolean = false) : ViewingHistorySource {
    var asked = 0
    val saves = mutableListOf<Triple<String, String, Int>>()

    override suspend fun position(videoId: String): TwitchPosition? {
        asked++
        if (fails) error("Twitch said no")
        return position
    }

    override suspend fun save(userId: String, videoId: String, seconds: Int): Boolean {
        if (fails) error("Twitch said no")
        saves += Triple(userId, videoId, seconds)
        return true
    }
}

/** No emote service; on the test's own thread, in its virtual time. */
internal fun noEmotes() = EmoteCatalog(emptySet(), background = EmptyCoroutineContext)

/** A channel's chat that says nothing and counts who listens. */
internal class QuietChat : ChatEventSource {
    val opened = mutableListOf<String>()
    var listening = 0
    override fun events(channelLogin: String): Flow<ChatEvent> = flow {
        opened += channelLogin
        listening++
        try {
            awaitCancellation()
        } finally {
            listening--
        }
    }
}
