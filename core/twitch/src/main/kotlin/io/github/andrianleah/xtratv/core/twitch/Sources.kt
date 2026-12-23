package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.Badge
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.serialization.json.JsonObject

/** Every followed channel that is live now. */
fun interface FollowedLiveSource {
    suspend fun followedLive(): List<LiveStream>
}

/** Channel points: the bonus waiting to be claimed on a channel, and claiming it. */
interface PointsSource {
    /** The id of the bonus waiting on [login]'s channel for the signed-in person, or null when there is none. */
    suspend fun availableClaim(login: String): String?

    /** Claims it: the points earned, or null when Twitch refused. */
    suspend fun claim(channelId: String, claimId: String): Int?
}

/**
 * The prediction running on [login]'s channel now (open or locked), as Twitch's JSON; null when none runs. `core/watch`,
 * which reads the same event from Hermes, makes a prediction of it.
 */
fun interface PredictionEventSource {
    suspend fun current(login: String): JsonObject?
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

/** What Search finds: the first 10 of each group; [more] holds each group that has a next page. */
data class SearchResults(
    val channels: List<ChannelResult>,
    val categories: List<Category>,
    val videos: List<Video> = emptyList(),
    val more: Set<SearchGroup> = emptySet(),
)

/** Channels, categories and videos matching a query, each group in Twitch's own order. */
fun interface SearchSource {
    suspend fun search(query: String): SearchResults
}

/** A category's header and its live streams, videos and clips, each a page after [cursor] (null: the first). */
interface CategorySource {
    /** Null when no category has that [name]. */
    suspend fun info(name: String): CategoryInfo?
    suspend fun streams(name: String, order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream>
    suspend fun videos(name: String, type: VideoType, order: VideoOrder, languages: Set<StreamLanguage>, cursor: String?): Page<Video>
    suspend fun clips(name: String, period: ClipPeriod, languages: Set<StreamLanguage>, cursor: String?): Page<Clip>
}

/**
 * Following a category, through [FollowSource]'s functions: `login` carries the category's name (for `followStatus`) and
 * `channelId` the game's id (for `follow` and `unfollow`; it is also `FollowStatus.channelId`). `FollowStatus.own` is always false.
 */
interface CategoryFollowSource : FollowSource

/** The categories the signed-in person follows, most watched first. */
fun interface FollowedCategoriesSource {
    suspend fun followedCategories(): List<Category>
}

/** Global chat badges and the channel's own; the channel's win on the same set and version. */
fun interface BadgeSource {
    suspend fun badges(channelLogin: String): List<Badge>
}

/** Who the account behind [token] is, asked with that token itself; null when Twitch refuses it. */
fun interface IdentitySource {
    suspend fun identity(token: AuthToken): TwitchIdentity?
}

/** The signed-in account's display name, or null when the token is refused (signed out elsewhere, expired). */
fun interface CurrentUserSource {
    suspend fun currentUser(): String?
}

/** The most watched live streams right now (Browse → Live). */
fun interface PopularLiveSource {
    suspend fun popularLive(): List<LiveStream>
}

/** Browse → Live: live streams in an [order], of [languages] (none chosen: all), a page after [cursor] (null: the first). */
fun interface LiveStreamsSource {
    suspend fun liveStreams(order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream>
}

/** The most watched categories right now (Browse → Categories), a page after [cursor] (null: the first). */
fun interface TopCategoriesSource {
    suspend fun topCategories(cursor: String?): Page<Category>
}

/** A channel's page; null when no channel has that login. */
fun interface ChannelSource {
    suspend fun channel(login: String): ChannelPage?
}

/** A channel's videos of one [type], in an [order], a page after [cursor] (null: the first). */
fun interface VideosSource {
    suspend fun videos(login: String, type: VideoType, order: VideoOrder, cursor: String?): Page<Video>
}

/** A channel's coming streams, soonest first; empty when it has no schedule. */
fun interface ScheduleSource {
    suspend fun schedule(login: String): List<ScheduleSegment>
}

/** A channel's most viewed clips of [period], a page after [cursor] (null: the first). */
fun interface ClipsSource {
    suspend fun clips(login: String, period: ClipPeriod, cursor: String?): Page<Clip>
}

/** The id of a live channel's in-progress recording: its newest archive, only while that is still `RECORDING`. */
fun interface RecordingSource {
    suspend fun recording(login: String): String?
}

/** Following a channel: whether the signed-in person does, and doing or undoing it. */
interface FollowSource {
    /** Null when nobody is signed in or no channel has that [login]. */
    suspend fun followStatus(login: String): FollowStatus?

    /** True when Twitch accepted it. */
    suspend fun follow(channelId: String): Boolean

    /** True when Twitch accepted it. */
    suspend fun unfollow(channelId: String): Boolean
}

/** Every channel the signed-in person follows (all pages, in Twitch's order). */
fun interface FollowedChannelsSource {
    suspend fun followedChannels(): List<FollowedChannel>
}

/** The latest [perChannel] videos of each of [channelIds], newest first across all of them. */
fun interface FollowedVideosSource {
    suspend fun latestVideos(channelIds: List<String>, perChannel: Int): List<Video>
}

/** One Search group continued ("Show all"): 30 a page after [cursor] (null: the first), in Twitch's order. */
interface SearchGroupSource {
    suspend fun channels(query: String, cursor: String?): Page<ChannelResult>
    suspend fun categories(query: String, cursor: String?): Page<Category>
    suspend fun videos(query: String, cursor: String?): Page<Video>
}
