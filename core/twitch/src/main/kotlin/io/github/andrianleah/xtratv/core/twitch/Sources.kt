package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Badge
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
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

data class SearchResults(val channels: List<ChannelResult>, val categories: List<Category>)

/** Channels (live first) and categories matching a query. */
fun interface SearchSource {
    suspend fun search(query: String): SearchResults
}

/** The live streams of a category, most watched first. */
fun interface CategoryStreamsSource {
    suspend fun categoryStreams(name: String): List<LiveStream>
}

/** Global chat badges and the channel's own; the channel's win on the same set and version. */
fun interface BadgeSource {
    suspend fun badges(channelLogin: String): List<Badge>
}

/** The signed-in account's display name, or null when the token is refused (signed out elsewhere, expired). */
fun interface CurrentUserSource {
    suspend fun currentUser(): String?
}
