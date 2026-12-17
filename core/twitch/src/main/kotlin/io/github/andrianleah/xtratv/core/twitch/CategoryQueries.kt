package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * A category: its header, live streams, videos and clips in pages, following it and the categories a person follows
 * (checked against Twitch on 2026-12-17). Every query is a named operation: Twitch answers "service error" to an anonymous one.
 * [followStatus], [follow] and [unfollow] carry the category's name and the game's id (see [CategoryFollowSource]).
 */
class CategoryQueries(private val gql: GqlClient) : CategorySource, CategoryFollowSource, FollowedCategoriesSource {
    override suspend fun info(name: String): CategoryInfo? {
        val game = gqlJson.decodeFromString<InfoResponse>(gql.query(INFO_QUERY, buildJsonObject { put("name", name) })).data?.game ?: return null
        val gameName = game.name ?: return null
        return CategoryInfo(gameName, game.displayName ?: gameName, game.boxArtURL, game.viewersCount ?: 0, game.broadcastersCount)
    }

    override suspend fun streams(name: String, order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream> {
        val variables = buildJsonObject {
            put("name", name)
            put("sort", order.twitch)
            if (languages.isNotEmpty()) putJsonArray("languages") { languages.forEach { add(it.name) } }
            cursor?.let { put("cursor", it) }
        }
        val streams = gqlJson.decodeFromString<StreamsResponse>(gql.query(STREAMS_QUERY, variables)).data?.game?.streams
        return Page(streams?.edges.orEmpty().mapNotNull { it.node?.toLiveStream() }, streams?.next(cursor))
    }

    override suspend fun videos(
        name: String, type: VideoType, order: VideoOrder, languages: Set<StreamLanguage>, cursor: String?,
    ): Page<Video> {
        val variables = buildJsonObject {
            put("name", name)
            putJsonArray("types") { add(type.twitch) }
            put("sort", order.twitch)
            if (languages.isNotEmpty()) putJsonArray("languages") { languages.forEach { add(it.videoCode) } }
            cursor?.let { put("cursor", it) }
        }
        val videos = gqlJson.decodeFromString<VideosResponse>(gql.query(VIDEOS_QUERY, variables)).data?.game?.videos
        val items = videos?.edges.orEmpty().mapNotNull { edge ->
            val v = edge.node ?: return@mapNotNull null
            val id = v.id ?: return@mapNotNull null
            // A video's channel is its owner; without one it belongs to no channel to open.
            val login = v.owner?.login ?: return@mapNotNull null
            Video(
                id, v.title.orEmpty(), v.lengthSeconds ?: 0, v.createdAt, v.viewCount ?: 0, v.previewThumbnailURL,
                login, v.owner.displayName ?: login, typeOf(v.broadcastType),
            )
        }
        return Page(items, videos?.next(cursor))
    }

    override suspend fun clips(name: String, period: ClipPeriod, languages: Set<StreamLanguage>, cursor: String?): Page<Clip> {
        val variables = buildJsonObject {
            put("name", name)
            put("period", period.twitch)
            if (languages.isNotEmpty()) putJsonArray("languages") { languages.forEach { add(it.name) } }
            cursor?.let { put("cursor", it) }
        }
        val clips = gqlJson.decodeFromString<ClipsResponse>(gql.query(CLIPS_QUERY, variables)).data?.game?.clips
        val items = clips?.edges.orEmpty().mapNotNull { edge ->
            val c = edge.node ?: return@mapNotNull null
            val slug = c.slug ?: return@mapNotNull null
            // A clip's channel is its broadcaster.
            val login = c.broadcaster?.login ?: return@mapNotNull null
            Clip(
                slug, c.title.orEmpty(), c.durationSeconds ?: 0, c.viewCount ?: 0, c.curator?.displayName, c.thumbnailURL,
                c.createdAt, login, c.broadcaster.displayName ?: login,
            )
        }
        return Page(items, clips?.next(cursor))
    }

    /** [login] is the category's name. Null when nobody is signed in or no category has that name. */
    override suspend fun followStatus(login: String): FollowStatus? {
        val data = gqlJson.decodeFromString<StatusResponse>(gql.query(FOLLOW_QUERY, buildJsonObject { put("name", login) })).data
        if (data?.currentUser?.id == null) return null
        val game = data.game ?: return null
        val id = game.id ?: return null
        return FollowStatus(channelId = id, own = false, followed = game.self?.follow != null)
    }

    /** [channelId] is the game's id. */
    override suspend fun follow(channelId: String): Boolean {
        val text = gql.persistedQuery("FollowGameButton_FollowGame", FOLLOW_HASH, buildJsonObject {
            putJsonObject("input") { put("gameID", channelId) }
        })
        val answer = gqlJson.decodeFromString<MutationResponse>(text)
        // Done only when Twitch answers with the follow it made.
        return answer.errors.isNullOrEmpty() && answer.data?.followGame?.game?.self?.follow != null
    }

    /** [channelId] is the game's id. */
    override suspend fun unfollow(channelId: String): Boolean {
        val text = gql.persistedQuery("FollowGameButton_UnfollowGame", UNFOLLOW_HASH, buildJsonObject {
            putJsonObject("input") { put("gameID", channelId) }
        })
        val answer = gqlJson.decodeFromString<MutationResponse>(text)
        // Twitch's answer has no `error` here: done when it answers with the mutation at all.
        return answer.errors.isNullOrEmpty() && answer.data?.unfollowGame != null
    }

    override suspend fun followedCategories(): List<Category> {
        val text = gql.query(FOLLOWED_QUERY, buildJsonObject { })
        val games = gqlJson.decodeFromString<FollowedResponse>(text).data?.currentUser?.followedGames
            ?: throw TwitchHttpException(200, "no followed categories in the answer: $text")
        return games.nodes.orEmpty().mapNotNull { game ->
            val name = game?.name ?: return@mapNotNull null
            Category(name, game.displayName ?: name, game.boxArtURL, game.viewersCount ?: 0)
        }.sortedByDescending { it.viewers }
    }

    private fun typeOf(broadcastType: String?) = when (broadcastType) {
        "HIGHLIGHT" -> VideoType.Highlight
        "UPLOAD", "PAST_PREMIERE" -> VideoType.Upload
        else -> VideoType.Archive
    }

    @Serializable private class InfoResponse(val data: InfoData? = null)
    @Serializable private class InfoData(val game: InfoGame? = null)
    @Serializable private class InfoGame(
        val name: String? = null, val displayName: String? = null, val boxArtURL: String? = null,
        val viewersCount: Int? = null, val broadcastersCount: Int? = null,
    )

    @Serializable private class StreamsResponse(val data: StreamsData? = null)
    @Serializable private class StreamsData(val game: StreamsGame? = null)
    @Serializable private class StreamsGame(val streams: NodeEdgesJson<StreamNodeJson>? = null)

    @Serializable private class VideosResponse(val data: VideosData? = null)
    @Serializable private class VideosData(val game: VideosGame? = null)
    @Serializable private class VideosGame(val videos: NodeEdgesJson<VideoJson>? = null)
    @Serializable private class VideoJson(
        val id: String? = null, val title: String? = null, val lengthSeconds: Int? = null, val createdAt: String? = null,
        val viewCount: Int? = null, val broadcastType: String? = null, val previewThumbnailURL: String? = null, val owner: PersonJson? = null,
    )

    @Serializable private class ClipsResponse(val data: ClipsData? = null)
    @Serializable private class ClipsData(val game: ClipsGame? = null)
    @Serializable private class ClipsGame(val clips: NodeEdgesJson<ClipJson>? = null)
    @Serializable private class ClipJson(
        val slug: String? = null, val title: String? = null, val durationSeconds: Int? = null, val viewCount: Int? = null,
        val createdAt: String? = null, val thumbnailURL: String? = null, val curator: PersonJson? = null, val broadcaster: PersonJson? = null,
    )
    @Serializable private class PersonJson(val login: String? = null, val displayName: String? = null)

    @Serializable private class StatusResponse(val data: StatusData? = null)
    @Serializable private class StatusData(val currentUser: IdJson? = null, val game: StatusGame? = null)
    @Serializable private class IdJson(val id: String? = null)
    @Serializable private class StatusGame(val id: String? = null, val self: GameSelf? = null)
    @Serializable private class GameSelf(val follow: JsonElement? = null)

    @Serializable private class MutationResponse(val data: MutationData? = null, val errors: List<JsonElement>? = null)
    @Serializable private class MutationData(val followGame: FollowPayload? = null, val unfollowGame: JsonElement? = null)
    @Serializable private class FollowPayload(val game: StatusGame? = null)

    @Serializable private class FollowedResponse(val data: FollowedData? = null)
    @Serializable private class FollowedData(val currentUser: FollowedUser? = null)
    @Serializable private class FollowedUser(val followedGames: FollowedGames? = null)
    @Serializable private class FollowedGames(val nodes: List<FollowedGame?>? = null)
    @Serializable private class FollowedGame(
        val name: String? = null, val displayName: String? = null, val boxArtURL: String? = null, val viewersCount: Int? = null,
    )

    companion object {
        private const val STREAM = BrowseQueries.STREAM
        const val INFO_QUERY = "query CategoryInfo(\$name: String!) { game(name: \$name) { name displayName " +
            "boxArtURL(width: 264, height: 352) viewersCount broadcastersCount } }"
        /** Twitch caps `streams(first:)` at 30. */
        const val STREAMS_QUERY = "query CategoryStreams(\$name: String!, \$sort: StreamSort, \$languages: [Language!], \$cursor: Cursor) { " +
            "game(name: \$name) { streams(first: 30, after: \$cursor, options: { sort: \$sort, broadcasterLanguages: \$languages }) { " +
            "edges { cursor node { $STREAM } } pageInfo { hasNextPage } } } }"
        const val VIDEOS_QUERY = "query CategoryVideos(\$name: String!, \$types: [BroadcastType!], \$sort: VideoSort, \$languages: [String!], " +
            "\$cursor: Cursor) { game(name: \$name) { videos(first: 30, after: \$cursor, types: \$types, sort: \$sort, languages: \$languages) { " +
            "edges { cursor node { id title lengthSeconds createdAt viewCount broadcastType previewThumbnailURL(width: 640, height: 360) " +
            "owner { login displayName } } } pageInfo { hasNextPage } } } }"
        const val CLIPS_QUERY = "query CategoryClips(\$name: String!, \$period: ClipsPeriod, \$languages: [Language!], \$cursor: Cursor) { " +
            "game(name: \$name) { clips(first: 30, after: \$cursor, criteria: { period: \$period, languages: \$languages }) { " +
            "edges { cursor node { slug title durationSeconds viewCount createdAt thumbnailURL curator { displayName } " +
            "broadcaster { login displayName } } } pageInfo { hasNextPage } } } }"
        const val FOLLOW_QUERY = "query CategoryFollow(\$name: String!) { currentUser { id } game(name: \$name) { id self { follow { followedAt } } } }"
        const val FOLLOWED_QUERY = "query FollowedCategories { currentUser { followedGames(first: 100, type: ALL) { nodes { name displayName " +
            "boxArtURL(width: 180, height: 240) viewersCount } } } }"
        const val FOLLOW_HASH = "b846b65ba4bc9a3561dbe2d069d95deed9b9e031bcfda2482d1bedd84a1c2eb3"
        const val UNFOLLOW_HASH = "811e02e396ebba0664f21ff002f2eff3c6f57e8af9aedb4f4dfa77cefd0db43d"
    }
}
