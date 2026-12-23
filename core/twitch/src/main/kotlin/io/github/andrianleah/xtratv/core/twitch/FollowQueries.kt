package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Following on Twitch: whether the person follows a channel, following and unfollowing it, every channel they follow,
 * those live now and their latest videos. Every query is a named operation: Twitch answers "service error" to an anonymous one.
 */
class FollowQueries(private val gql: GqlClient) : FollowSource, FollowedLiveSource, FollowedChannelsSource, FollowedVideosSource {
    override suspend fun followStatus(name: String): FollowStatus? =
        gql.query(STATUS_QUERY, buildJsonObject { put("login", name) }, sure = { it.followed }) { data: StatusData ->
            val me = data.currentUser?.id
            val channel = data.user?.id
            if (me == null || channel == null) null else FollowStatus(id = channel, own = me == channel, followed = data.user.self?.follower != null)
        }

    override suspend fun follow(id: String): Boolean {
        val input = buildJsonObject {
            put("targetID", id)
            put("disableNotifications", false)
        }
        // Done only when Twitch answers with the follow it made.
        return gql.persistedMutation("FollowButton_FollowUser", FOLLOW_HASH, input, "followUser")?.let { it.present("follow") && !it.present("error") } == true
    }

    override suspend fun unfollow(id: String): Boolean {
        val result = gql.persistedMutation("FollowButton_UnfollowUser", UNFOLLOW_HASH, buildJsonObject { put("targetID", id) }, "unfollowUser")
        // Twitch's answer has no `error` here: done when it answers with the mutation at all.
        return result?.present("error") == false
    }

    override suspend fun followedLive(): List<LiveStream> = everyPage({ it.login }) { cursor ->
        gql.query(FOLLOWED_LIVE_QUERY, buildJsonObject { put("cursor", cursor) }, sure = { it.items.isNotEmpty() }) { data: FollowsData ->
            data.currentUser?.followedLiveUsers?.page(cursor) { it.toLiveStream() }
        }
    }

    override suspend fun followedChannels(): List<FollowedChannel> = everyPage({ it.login }) { cursor ->
        gql.query(FOLLOWED_CHANNELS_QUERY, buildJsonObject { put("cursor", cursor) }, sure = { it.items.isNotEmpty() }) { data: FollowsData ->
            data.currentUser?.follows?.let { follows -> Page(follows.edges.mapNotNull { it.toChannel() }, follows.next(cursor)) }
        }
    }

    /** Every page [ask] gives, one after the other, each [key] once; without a list Twitch did not know who asks, which is a failure. */
    private suspend fun <T> everyPage(key: (T) -> String, ask: suspend (cursor: String?) -> Page<T>?): List<T> {
        var items = emptyList<T>()
        var cursor: String? = null
        do {
            val page = ask(cursor) ?: throw TwitchGqlException("no followed channels in the answer")
            items = items.plusNew(page.items, key)
            cursor = page.next
        } while (cursor != null)
        return items
    }

    private fun FollowEdge.toChannel(): FollowedChannel? {
        val id = node?.id ?: return null
        val login = node.login ?: return null
        return FollowedChannel(
            id = id, login = login, displayName = node.displayName ?: login, avatarUrl = node.profileImageURL,
            colorHex = node.colorHex, followedAt = followedAt,
            lastLiveAt = node.lastBroadcast?.startedAt, viewers = node.stream?.viewersCount,
        )
    }

    override suspend fun latestVideos(channelIds: List<String>, perChannel: Int): List<Video> {
        if (channelIds.isEmpty()) return emptyList()
        val variables = buildJsonObject {
            putJsonArray("ids") { channelIds.forEach { add(it) } }
            put("first", perChannel)
        }
        // No list at all, or no video beside an error, is Twitch's failure, not "no videos": the tab offers to try again.
        return gql.query(FOLLOWED_VIDEOS_QUERY, variables, sure = { it.isNotEmpty() }) { data: VideosData ->
            data.users?.filterNotNull()?.flatMap { user ->
                val login = user.login ?: return@flatMap emptyList()
                user.videos?.edges.orEmpty().mapNotNull { it.node?.toVideo(login, user.displayName ?: login) }
            }?.sortedByDescending { it.createdAt.orEmpty() }
        } ?: throw TwitchGqlException("no followed channels' videos in the answer")
    }

    @Serializable private class StatusData(val currentUser: IdJson? = null, val user: StatusUser? = null)
    @Serializable private class IdJson(val id: String? = null)
    @Serializable private class StatusUser(val id: String? = null, val self: UserSelf? = null)
    @Serializable private class UserSelf(val follower: FollowerJson? = null)
    @Serializable private class FollowerJson(val followedAt: String? = null)

    @Serializable private class FollowsData(val currentUser: FollowsUser? = null)
    @Serializable private class FollowsUser(val follows: FollowsJson? = null, val followedLiveUsers: NodeEdgesJson<CasterJson>? = null)
    @Serializable private class FollowsJson(
        override val edges: List<FollowEdge> = emptyList(), override val pageInfo: PageInfoJson? = null,
    ) : EdgePage
    @Serializable private class FollowEdge(
        override val cursor: String? = null, val followedAt: String? = null, val node: CasterJson? = null,
    ) : CursorEdge

    @Serializable private class VideosData(val users: List<VideosUser?>? = null)
    @Serializable private class VideosUser(val login: String? = null, val displayName: String? = null, val videos: NodeEdgesJson<VideoNodeJson>? = null)

    companion object {
        const val STATUS_QUERY = "query FollowStatus(\$login: String!) { currentUser { id } user(login: \$login) { id self { follower { followedAt } } } }"
        const val FOLLOWED_LIVE_QUERY = "query FollowedLive(\$cursor: Cursor) { currentUser { followedLiveUsers(first: 100, " +
            "after: \$cursor) { edges { cursor node { $LIVE_CHANNEL_FIELDS } } pageInfo { hasNextPage } } } }"
        const val FOLLOWED_CHANNELS_QUERY = "query FollowedChannels(\$cursor: Cursor) { currentUser { follows(first: 100, after: \$cursor) { " +
            "edges { cursor followedAt node { id login displayName profileImageURL(width: 150) primaryColorHex " +
            "lastBroadcast { startedAt } stream { viewersCount } } } pageInfo { hasNextPage } } } }"
        const val FOLLOWED_VIDEOS_QUERY = "query FollowedVideos(\$ids: [ID!], \$first: Int) { users(ids: \$ids) { login displayName " +
            "videos(first: \$first, sort: TIME) { edges { node { $VIDEO_FIELDS } } } } }"
        const val FOLLOW_HASH = "800e7346bdf7e5278a3c1d3f21b2b56e2639928f86815677a7126b093b2fdd08"
        const val UNFOLLOW_HASH = "f7dae976ebf41c755ae2d758546bfd176b4eeb856656098bb40e0a672ca0d880"
    }
}
