package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.model.LiveStream

/** Every followed channel that is live now. */
fun interface FollowedLiveSource {
    suspend fun followedLive(): List<LiveStream>
}

/** One channel's stream details; null when it is offline or does not exist. */
fun interface StreamInfoSource {
    suspend fun streamInfo(login: String): LiveStream?
}

/** The device-code sign-in: a code to show, then polls until the user confirms it. */
interface DeviceSignIn {
    suspend fun start(): DeviceCode
    suspend fun poll(code: DeviceCode): PollResult
}

/** A channel's multivariant playlist for one player type. */
interface MasterResolver {
    suspend fun resolve(login: String, playerType: String = "site"): MasterResult
}
