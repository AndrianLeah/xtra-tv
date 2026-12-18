package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Following on Twitch: whether the person follows a channel, following and unfollowing it, every channel they follow and
 * those channels' latest videos. Every query is a named operation: Twitch answers "service error" to an anonymous one.
 */
class FollowQueries(private val gql: GqlClient) : FollowSource, FollowedChannelsSource, FollowedVideosSource {
    override suspend fun followStatus(login: String): FollowStatus? {
        val data = gqlJson.decodeFromString<StatusResponse>(gql.query(STATUS_QUERY, buildJsonObject { put("login", login) })).data
        val me = data?.currentUser?.id ?: return null
        val channel = data.user?.id ?: return null
        return FollowStatus(channelId = channel, own = me == channel, followed = data.user.self?.follower != null)
    }

    override suspend fun follow(channelId: String): Boolean {
        val answer = gql.mutate("FollowButton_FollowUser", FOLLOW_HASH, buildJsonObject {
            put("targetID", channelId)
            put("disableNotifications", false)
        })
        // Done only when Twitch answers with the follow it made.
        val result = answer.result("followUser") as? JsonObject
        return answer.errors.isNullOrEmpty() && result?.let { it.present("follow") && !it.present("error") } == true
    }

    override suspend fun unfollow(channelId: String): Boolean {
        val answer = gql.mutate("FollowButton_UnfollowUser", UNFOLLOW_HASH, buildJsonObject { put("targetID", channelId) })
        // Twitch's answer has no `error` here: done when it answers with the mutation at all.
        val result = answer.result("unfollowUser") as? JsonObject
        return answer.errors.isNullOrEmpty() && result?.let { !it.present("error") } == true
    }

    override suspend fun followedChannels(): List<FollowedChannel> {
        var channels = emptyList<FollowedChannel>()
        var cursor: String? = null
        do {
            val text = gql.query(FOLLOWED_CHANNELS_QUERY, buildJsonObject { put("cursor", cursor) })
            val follows = gqlJson.decodeFromString<FollowsResponse>(text).data?.currentUser?.follows
                ?: throw TwitchHttpException(200, "no followed channels in the answer: $text")
            val page = follows.edges.mapNotNull { edge ->
                val node = edge.node ?: return@mapNotNull null
                val id = node.id ?: return@mapNotNull null
                val login = node.login ?: return@mapNotNull null
                FollowedChannel(
                    id = id, login = login, displayName = node.displayName ?: login, avatarUrl = node.profileImageURL,
                    colorHex = node.primaryColorHex?.takeIf { it.isNotBlank() }, followedAt = edge.followedAt,
                    lastLiveAt = node.lastBroadcast?.startedAt, viewers = node.stream?.viewersCount,
                )
            }
            channels = channels.plusNew(page) { it.login }
            cursor = follows.next(cursor)
        } while (cursor != null)
        return channels
    }

    override suspend fun latestVideos(channelIds: List<String>, perChannel: Int): List<Video> {
        if (channelIds.isEmpty()) return emptyList()
        val text = gql.query(FOLLOWED_VIDEOS_QUERY, buildJsonObject {
            putJsonArray("ids") { channelIds.forEach { add(it) } }
            put("first", perChannel)
        })
        // No list at all is Twitch's error, not "no videos": it fails, so the tab offers to try again.
        val users = gqlJson.decodeFromString<VideosResponse>(text).data?.users
            ?: throw TwitchHttpException(200, "no followed channels' videos in the answer: $text")
        return users.filterNotNull().flatMap { user ->
            val login = user.login ?: return@flatMap emptyList()
            user.videos?.edges.orEmpty().mapNotNull { it.node?.toVideo(login, user.displayName ?: login) }
        }.sortedByDescending { it.createdAt.orEmpty() }
    }

    @Serializable private class StatusResponse(val data: StatusData? = null)
    @Serializable private class StatusData(val currentUser: IdJson? = null, val user: StatusUser? = null)
    @Serializable private class IdJson(val id: String? = null)
    @Serializable private class StatusUser(val id: String? = null, val self: UserSelf? = null)
    @Serializable private class UserSelf(val follower: FollowerJson? = null)
    @Serializable private class FollowerJson(val followedAt: String? = null)

    @Serializable private class FollowsResponse(val data: FollowsData? = null)
    @Serializable private class FollowsData(val currentUser: FollowsUser? = null)
    @Serializable private class FollowsUser(val follows: FollowsJson? = null)
    @Serializable private class FollowsJson(
        override val edges: List<FollowEdge> = emptyList(), override val pageInfo: PageInfoJson? = null,
    ) : EdgePage
    @Serializable private class FollowEdge(
        override val cursor: String? = null, val followedAt: String? = null, val node: FollowNode? = null,
    ) : CursorEdge
    @Serializable private class FollowNode(
        val id: String? = null, val login: String? = null, val displayName: String? = null, val profileImageURL: String? = null,
        val primaryColorHex: String? = null, val lastBroadcast: LastBroadcast? = null, val stream: ViewersJson? = null,
    )
    @Serializable private class LastBroadcast(val startedAt: String? = null)
    @Serializable private class ViewersJson(val viewersCount: Int? = null)

    @Serializable private class VideosResponse(val data: VideosData? = null)
    @Serializable private class VideosData(val users: List<VideosUser?>? = null)
    @Serializable private class VideosUser(val login: String? = null, val displayName: String? = null, val videos: NodeEdgesJson<VideoNodeJson>? = null)

    companion object {
        const val STATUS_QUERY = "query FollowStatus(\$login: String!) { currentUser { id } user(login: \$login) { id self { follower { followedAt } } } }"
        const val FOLLOWED_CHANNELS_QUERY = "query FollowedChannels(\$cursor: Cursor) { currentUser { follows(first: 100, after: \$cursor) { " +
            "edges { cursor followedAt node { id login displayName profileImageURL(width: 150) primaryColorHex " +
            "lastBroadcast { startedAt } stream { viewersCount } } } pageInfo { hasNextPage } } } }"
        const val FOLLOWED_VIDEOS_QUERY = "query FollowedVideos(\$ids: [ID!], \$first: Int) { users(ids: \$ids) { login displayName " +
            "videos(first: \$first, sort: TIME) { edges { node { $VIDEO_FIELDS } } } } }"
        const val FOLLOW_HASH = "800e7346bdf7e5278a3c1d3f21b2b56e2639928f86815677a7126b093b2fdd08"
        const val UNFOLLOW_HASH = "f7dae976ebf41c755ae2d758546bfd176b4eeb856656098bb40e0a672ca0d880"
    }
}
