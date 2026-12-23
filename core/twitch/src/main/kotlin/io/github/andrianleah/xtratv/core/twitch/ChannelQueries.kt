package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.model.toInstantOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** A channel's page, stream, videos, clips and schedule (plain queries, checked against Twitch on 2026-12-13). */
class ChannelQueries(private val gql: GqlClient) : ChannelSource, StreamInfoSource, VideosSource, ClipsSource, RecordingSource, ScheduleSource {
    override suspend fun channel(login: String): ChannelPage? =
        gql.query(CHANNEL_QUERY, buildJsonObject { put("login", login) }, sure = { it.live != null || !failedOn("stream") }) { data: UserData<CasterJson> ->
            data.user?.toPage()
        }

    private fun CasterJson.toPage(): ChannelPage? {
        val userLogin = login ?: return null
        return ChannelPage(
            id = id.orEmpty(), login = userLogin, displayName = displayName ?: userLogin, avatarUrl = profileImageURL,
            colorHex = colorHex, followers = followers?.totalCount ?: 0,
            description = description?.takeIf { it.isNotBlank() }, live = toLiveStream(),
            lastLiveAt = lastBroadcast?.startedAt,
        )
    }

    override suspend fun streamInfo(login: String): LiveStream? =
        gql.query(STREAM_INFO_QUERY, buildJsonObject { put("login", login) }) { data: UserData<CasterJson> -> data.user?.toLiveStream() }

    override suspend fun videos(login: String, type: VideoType, order: VideoOrder, cursor: String?): Page<Video> {
        val variables = buildJsonObject {
            put("login", login)
            putJsonArray("types") { add(JsonPrimitive(type.twitch)) }
            put("sort", order.twitch)
            cursor?.let { put("cursor", it) }
        }
        return gql.page(VIDEOS_QUERY, variables) { data: UserData<VideosUser> ->
            val channelLogin = data.user?.login ?: login
            data.user?.videos?.page(cursor) { it.toVideo(channelLogin, data.user.displayName ?: channelLogin) }
        }
    }

    override suspend fun clips(login: String, period: ClipPeriod, cursor: String?): Page<Clip> {
        val variables = buildJsonObject { put("login", login); put("period", period.twitch); cursor?.let { put("cursor", it) } }
        return gql.page(CLIPS_QUERY, variables) { data: UserData<ClipsUser> ->
            val channelLogin = data.user?.login ?: login
            data.user?.clips?.page(cursor) { it.toClip(channelLogin, data.user.displayName ?: channelLogin) }
        }
    }

    override suspend fun schedule(login: String): List<ScheduleSegment> =
        gql.query(SCHEDULE_QUERY, buildJsonObject { put("login", login) }, sure = { it.isNotEmpty() }) { data: UserData<ScheduleUser> ->
            data.user?.channel?.schedule?.segmentList?.edges?.mapNotNull { it.node?.toSegment() }
        }.orEmpty()

    private fun SegmentJson.toSegment(): ScheduleSegment? {
        val segmentId = id ?: return null
        val start = startAt.toInstantOrNull() ?: return null
        val category = categories.orEmpty().firstOrNull()
        return ScheduleSegment(
            segmentId, title.orEmpty(), start, endAt.toInstantOrNull(), isCancelled ?: false, category?.displayName, category?.boxArtURL,
        )
    }

    override suspend fun recording(login: String): String? {
        val archives = gql.query(RECORDING_QUERY, buildJsonObject { put("login", login) }) { data: UserData<RecordingUser> -> data.user?.videos?.edges }
        return archives?.firstOrNull()?.node?.takeIf { it.status == "RECORDING" }?.id
    }

    @Serializable private class UserData<T>(val user: T? = null)
    @Serializable private class VideosUser(val login: String? = null, val displayName: String? = null, val videos: NodeEdgesJson<VideoNodeJson>? = null)
    @Serializable private class ClipsUser(val login: String? = null, val displayName: String? = null, val clips: NodeEdgesJson<ClipNodeJson>? = null)
    @Serializable private class ScheduleUser(val channel: ScheduleChannel? = null)
    @Serializable private class ScheduleChannel(val schedule: ScheduleJson? = null)
    @Serializable private class ScheduleJson(val segmentList: SegmentList? = null)
    @Serializable private class SegmentList(val edges: List<SegmentEdge>? = null)
    @Serializable private class SegmentEdge(val node: SegmentJson? = null)
    @Serializable private class SegmentJson(
        val id: String? = null, val title: String? = null, val startAt: String? = null, val endAt: String? = null,
        val isCancelled: Boolean? = null, val categories: List<SegmentCategory>? = null,
    )
    @Serializable private class SegmentCategory(val displayName: String? = null, val boxArtURL: String? = null)
    @Serializable private class RecordingUser(val videos: NodeEdgesJson<RecordingJson>? = null)
    @Serializable private class RecordingJson(val id: String? = null, val status: String? = null)

    companion object {
        const val CHANNEL_QUERY = "query Channel(\$login: String!) { user(login: \$login) { id login displayName description profileImageURL(width: 150) " +
            "primaryColorHex followers { totalCount } lastBroadcast { startedAt } stream { title viewersCount createdAt previewImageURL(width: 640, height: 360) game { displayName } } } }"
        const val STREAM_INFO_QUERY = "query StreamInfo(\$login: String!) { user(login: \$login) { $LIVE_CHANNEL_FIELDS } }"
        const val VIDEOS_QUERY = "query ChannelVideos(\$login: String!, \$types: [BroadcastType!], \$sort: VideoSort, \$cursor: Cursor) { " +
            "user(login: \$login) { login displayName " +
            "videos(first: 40, after: \$cursor, types: \$types, sort: \$sort) { edges { cursor node { $VIDEO_FIELDS } } pageInfo { hasNextPage } } } }"
        /** The segments from now on (`segmentList`, never `segments`, which starts at the beginning of the week). */
        const val SCHEDULE_QUERY = "query ChannelSchedule(\$login: String!) { user(login: \$login) { channel { schedule { segmentList(first: 10) { " +
            "edges { node { id title startAt endAt isCancelled categories { displayName boxArtURL(width: 144, height: 192) } } } } } } } }"
        /** The newest archive and its status (`RECORDING` while the broadcast goes on), sent with the account's token. */
        const val RECORDING_QUERY = "query Recording(\$login: String!) { user(login: \$login) { videos(first: 1, type: ARCHIVE, sort: TIME) { " +
            "edges { node { id status } } } } }"
        const val CLIPS_QUERY = "query Clips(\$login: String!, \$period: ClipsPeriod, \$cursor: Cursor) { user(login: \$login) { login displayName " +
            "clips(first: 40, after: \$cursor, criteria: { period: \$period, sort: VIEWS_DESC }) { edges { cursor node { $CLIP_FIELDS } } pageInfo { hasNextPage } } } }"
    }
}
