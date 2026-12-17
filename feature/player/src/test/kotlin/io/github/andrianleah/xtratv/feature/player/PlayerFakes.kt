package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.RecordingLookup
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakePlayer : LiveStreamPlayer {
    val played = mutableListOf<Pair<String, String>>()
    val calls = mutableListOf<String>()
    var behind = 0L
    override val adState = MutableStateFlow<AdState>(AdState.Clean)
    override val qualities = MutableStateFlow<List<Quality>>(emptyList())
    override val ended = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val mediaPlayer = null
    override fun play(channel: String, masterUrl: String) { played += channel to masterUrl; calls += "play" }
    override fun useProxies(on: Boolean) { calls += "proxies:$on" }
    var stops = 0
    override fun stop() { stops++ }
    override fun selectQuality(quality: Quality?) { calls += "quality:$quality" }
    override val paused = MutableStateFlow(false)
    override fun playVod(url: String, startMs: Long) { calls += "vod:$url@$startMs" }
    override fun playClip(url: String) { calls += "clip:$url" }
    override fun playRecording(url: String, behindLiveMs: Long) { calls += "rec:$url@$behindLiveMs" }
    override fun behindLiveMs() = behind
    override fun positionMs() = 0L
    override fun durationMs() = 0L
    override fun seekBy(deltaMs: Long) { calls += "seek:$deltaMs" }
    override fun togglePause() = Unit

    val recordings get() = calls.filter { it.startsWith("rec:") }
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
    override suspend fun followStatus(login: String): FollowStatus? { asked += "status $login"; return status }
    override suspend fun follow(channelId: String): Boolean { asked += "follow $channelId"; return answer() }
    override suspend fun unfollow(channelId: String): Boolean { asked += "unfollow $channelId"; return answer() }
}
