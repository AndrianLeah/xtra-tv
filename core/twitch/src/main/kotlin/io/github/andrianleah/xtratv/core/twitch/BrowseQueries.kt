package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject

/** Browse: the most watched live streams and categories (plain queries, checked against Twitch on 2026-12-13). */
class BrowseQueries(private val gql: GqlClient) : PopularLiveSource, TopCategoriesSource {
    override suspend fun popularLive(): List<LiveStream> =
        gqlJson.decodeFromString<PopularResponse>(gql.query(POPULAR_QUERY, buildJsonObject { }))
            .data?.streams?.edges.orEmpty().mapNotNull { it.node?.toLiveStream() }

    override suspend fun topCategories(): List<Category> =
        gqlJson.decodeFromString<TopResponse>(gql.query(TOP_CATEGORIES_QUERY, buildJsonObject { }))
            .data?.games?.edges.orEmpty().mapNotNull { edge ->
                val game = edge.node ?: return@mapNotNull null
                val name = game.name ?: return@mapNotNull null
                Category(name, game.displayName ?: name, game.boxArtURL, game.viewersCount ?: 0)
            }

    @Serializable private class PopularResponse(val data: PopularData? = null)
    @Serializable private class PopularData(val streams: NodeEdgesJson<StreamNodeJson>? = null)
    @Serializable private class TopResponse(val data: TopData? = null)
    @Serializable private class TopData(val games: NodeEdgesJson<GameJson>? = null)
    @Serializable private class GameJson(val name: String? = null, val displayName: String? = null, val boxArtURL: String? = null, val viewersCount: Int? = null)

    companion object {
        /** Twitch caps `streams(first:)` at 30. */
        const val POPULAR_QUERY = "query { streams(first: 30) { edges { node { title viewersCount createdAt previewImageURL(width: 640, height: 360) " +
            "game { displayName } broadcaster { id login displayName profileImageURL(width: 70) primaryColorHex } } } } }"
        const val TOP_CATEGORIES_QUERY = "query { games(first: 60) { edges { node { name displayName boxArtURL(width: 180, height: 240) viewersCount } } } }"
    }
}
