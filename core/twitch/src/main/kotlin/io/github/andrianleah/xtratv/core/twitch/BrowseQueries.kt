package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** Browse: live streams in an order and languages, the most watched categories, both in pages (checked against Twitch on 2026-12-17). */
class BrowseQueries(private val gql: GqlClient) : PopularLiveSource, LiveStreamsSource, TopCategoriesSource {
    override suspend fun popularLive(): List<LiveStream> =
        gqlJson.decodeFromString<PopularResponse>(gql.query(POPULAR_QUERY, buildJsonObject { }))
            .data?.streams?.edges.orEmpty().mapNotNull { it.node?.toLiveStream() }

    override suspend fun liveStreams(order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream> {
        val variables = buildJsonObject {
            put("sort", order.twitch)
            if (languages.isNotEmpty()) putJsonArray("languages") { languages.forEach { add(it.name) } }
            cursor?.let { put("cursor", it) }
        }
        val streams = gqlJson.decodeFromString<PopularResponse>(gql.query(LIVE_QUERY, variables)).data?.streams
        return Page(streams?.edges.orEmpty().mapNotNull { it.node?.toLiveStream() }, streams?.next(cursor))
    }

    override suspend fun topCategories(cursor: String?): Page<Category> {
        val variables = buildJsonObject { cursor?.let { put("cursor", it) } }
        val games = gqlJson.decodeFromString<TopResponse>(gql.query(TOP_CATEGORIES_QUERY, variables)).data?.games
        val categories = games?.edges.orEmpty().mapNotNull { edge ->
            val game = edge.node ?: return@mapNotNull null
            val name = game.name ?: return@mapNotNull null
            Category(name, game.displayName ?: name, game.boxArtURL, game.viewersCount ?: 0)
        }
        return Page(categories, games?.next(cursor))
    }

    @Serializable private class PopularResponse(val data: PopularData? = null)
    @Serializable private class PopularData(val streams: NodeEdgesJson<StreamNodeJson>? = null)
    @Serializable private class TopResponse(val data: TopData? = null)
    @Serializable private class TopData(val games: NodeEdgesJson<GameJson>? = null)
    @Serializable private class GameJson(val name: String? = null, val displayName: String? = null, val boxArtURL: String? = null, val viewersCount: Int? = null)

    companion object {
        internal const val STREAM = "title viewersCount createdAt previewImageURL(width: 640, height: 360) " +
            "game { displayName } broadcaster { id login displayName profileImageURL(width: 70) primaryColorHex }"

        /** Twitch caps `streams(first:)` at 30. */
        const val POPULAR_QUERY = "query { streams(first: 30) { edges { node { $STREAM } } } }"
        const val LIVE_QUERY = "query BrowseLive(\$sort: StreamSort, \$languages: [Language!], \$cursor: Cursor) { streams(first: 30, after: \$cursor, " +
            "options: { sort: \$sort, broadcasterLanguages: \$languages }) { edges { cursor node { $STREAM } } pageInfo { hasNextPage } } }"
        const val TOP_CATEGORIES_QUERY = "query TopCategories(\$cursor: Cursor) { games(first: 60, after: \$cursor) { edges { cursor node { name displayName " +
            "boxArtURL(width: 180, height: 240) viewersCount } } pageInfo { hasNextPage } } }"
    }
}
