package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A channel's page, past broadcasts and clips (plain queries, checked against Twitch on 2026-12-13). */
class ChannelQueries(private val gql: GqlClient) : ChannelSource, VideosSource, ClipsSource, RecordingSource {
    override suspend fun channel(login: String): ChannelPage? {
        val user = gqlJson.decodeFromString<UserResponse<ChannelUser>>(gql.query(CHANNEL_QUERY, buildJsonObject { put("login", login) })).data?.user
            ?: return null
        val userLogin = user.login ?: return null
        val caster = CasterJson(user.id, user.login, user.displayName, user.profileImageURL, user.primaryColorHex)
        return ChannelPage(
            id = user.id.orEmpty(), login = userLogin, displayName = user.displayName ?: userLogin, avatarUrl = user.profileImageURL,
            colorHex = user.primaryColorHex?.takeIf { it.isNotBlank() }, followers = user.followers?.totalCount ?: 0,
            description = user.description?.takeIf { it.isNotBlank() }, live = user.stream?.toLiveStream(caster),
        )
    }

    override suspend fun videos(login: String, cursor: String?): Page<Video> {
        val variables = buildJsonObject { put("login", login); cursor?.let { put("cursor", it) } }
        val user = gqlJson.decodeFromString<UserResponse<VideosUser>>(gql.query(VIDEOS_QUERY, variables)).data?.user
            ?: return Page(emptyList(), null)
        val channelLogin = user.login ?: login
        val videos = user.videos?.edges.orEmpty().mapNotNull { edge ->
            val v = edge.node ?: return@mapNotNull null
            val id = v.id ?: return@mapNotNull null
            Video(id, v.title.orEmpty(), v.lengthSeconds ?: 0, v.createdAt, v.viewCount ?: 0, v.previewThumbnailURL, channelLogin, user.displayName ?: channelLogin)
        }
        return Page(videos, user.videos?.next(cursor))
    }

    override suspend fun clips(login: String, period: ClipPeriod, cursor: String?): Page<Clip> {
        val variables = buildJsonObject { put("login", login); put("period", period.twitch); cursor?.let { put("cursor", it) } }
        val user = gqlJson.decodeFromString<UserResponse<ClipsUser>>(gql.query(CLIPS_QUERY, variables)).data?.user
            ?: return Page(emptyList(), null)
        val channelLogin = user.login ?: login
        val clips = user.clips?.edges.orEmpty().mapNotNull { edge ->
            val c = edge.node ?: return@mapNotNull null
            val slug = c.slug ?: return@mapNotNull null
            Clip(slug, c.title.orEmpty(), c.durationSeconds ?: 0, c.viewCount ?: 0, c.curator?.displayName, c.thumbnailURL, c.createdAt, channelLogin, user.displayName ?: channelLogin)
        }
        return Page(clips, user.clips?.next(cursor))
    }

    override suspend fun recording(login: String): String? {
        val user = gqlJson.decodeFromString<UserResponse<RecordingUser>>(gql.query(RECORDING_QUERY, buildJsonObject { put("login", login) })).data?.user
        val newest = user?.videos?.edges?.firstOrNull()?.node ?: return null
        return newest.id?.takeIf { newest.status == "RECORDING" }
    }

    @Serializable private class UserResponse<T>(val data: UserData<T>? = null)
    @Serializable private class UserData<T>(val user: T? = null)
    @Serializable private class ChannelUser(
        val id: String? = null, val login: String? = null, val displayName: String? = null, val description: String? = null,
        val profileImageURL: String? = null, val primaryColorHex: String? = null, val followers: Followers? = null, val stream: StreamNodeJson? = null,
    )
    @Serializable private class Followers(val totalCount: Int? = null)
    @Serializable private class VideosUser(val login: String? = null, val displayName: String? = null, val videos: NodeEdgesJson<VideoJson>? = null)
    @Serializable private class VideoJson(
        val id: String? = null, val title: String? = null, val lengthSeconds: Int? = null, val createdAt: String? = null,
        val viewCount: Int? = null, val previewThumbnailURL: String? = null,
    )
    @Serializable private class ClipsUser(val login: String? = null, val displayName: String? = null, val clips: NodeEdgesJson<ClipJson>? = null)
    @Serializable private class ClipJson(
        val slug: String? = null, val title: String? = null, val durationSeconds: Int? = null, val viewCount: Int? = null,
        val createdAt: String? = null, val thumbnailURL: String? = null, val curator: Curator? = null,
    )
    @Serializable private class Curator(val displayName: String? = null)
    @Serializable private class RecordingUser(val videos: NodeEdgesJson<RecordingJson>? = null)
    @Serializable private class RecordingJson(val id: String? = null, val status: String? = null)

    companion object {
        const val CHANNEL_QUERY = "query Channel(\$login: String!) { user(login: \$login) { id login displayName description profileImageURL(width: 150) " +
            "primaryColorHex followers { totalCount } stream { title viewersCount createdAt previewImageURL(width: 640, height: 360) game { displayName } } } }"
        const val VIDEOS_QUERY = "query Videos(\$login: String!, \$cursor: Cursor) { user(login: \$login) { login displayName " +
            "videos(first: 40, after: \$cursor, type: ARCHIVE, sort: TIME) { edges { cursor node { id title lengthSeconds createdAt viewCount " +
            "previewThumbnailURL(width: 640, height: 360) } } pageInfo { hasNextPage } } } }"
        /** The newest archive and its status (`RECORDING` while the broadcast goes on), sent with the account's token. */
        const val RECORDING_QUERY = "query Recording(\$login: String!) { user(login: \$login) { videos(first: 1, type: ARCHIVE, sort: TIME) { " +
            "edges { node { id status } } } } }"
        const val CLIPS_QUERY = "query Clips(\$login: String!, \$period: ClipsPeriod, \$cursor: Cursor) { user(login: \$login) { login displayName " +
            "clips(first: 40, after: \$cursor, criteria: { period: \$period, sort: VIEWS_DESC }) { edges { cursor node { slug title durationSeconds " +
            "viewCount createdAt thumbnailURL curator { displayName } } } pageInfo { hasNextPage } } } }"
    }
}
