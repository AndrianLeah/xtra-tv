package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.ChannelResult
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Search: the first 10 of channels, categories and videos, and each group continued 30 at a time (checked against Twitch on 2026-12-17). */
class SearchQueries(private val gql: GqlClient) : SearchSource, SearchGroupSource {
    override suspend fun search(query: String): SearchResults {
        val text = gql.query(SEARCH_QUERY, buildJsonObject { put("q", query) }, withAuth = false)
        val found = gqlJson.decodeFromString<SearchResponse>(text).data?.searchFor
        val more = SearchGroup.entries.filterTo(linkedSetOf()) { group ->
            when (group) {
                SearchGroup.Channels -> found?.channels?.cursor
                SearchGroup.Categories -> found?.games?.cursor
                SearchGroup.Videos -> found?.videos?.cursor
            }.isNullOrBlank().not()
        }
        return SearchResults(
            channels = channelsOf(found?.channels),
            categories = categoriesOf(found?.games),
            videos = videosOf(found?.videos),
            more = more,
        )
    }

    override suspend fun channels(query: String, cursor: String?): Page<ChannelResult> {
        val found = group(query, SearchGroup.Channels, cursor)?.channels
        return Page(channelsOf(found), found?.next())
    }

    override suspend fun categories(query: String, cursor: String?): Page<Category> {
        val found = group(query, SearchGroup.Categories, cursor)?.games
        return Page(categoriesOf(found), found?.next())
    }

    override suspend fun videos(query: String, cursor: String?): Page<Video> {
        val found = group(query, SearchGroup.Videos, cursor)?.videos
        return Page(videosOf(found), found?.next())
    }

    private suspend fun group(query: String, group: SearchGroup, cursor: String?): SearchFor? {
        val variables = buildJsonObject {
            put("q", query)
            put("index", group.twitch)
            cursor?.let { put("cursor", it) }
        }
        return gqlJson.decodeFromString<SearchResponse>(gql.query(SEARCH_GROUP_QUERY, variables, withAuth = false)).data?.searchFor
    }

    private fun channelsOf(group: Group<SearchUser>?): List<ChannelResult> = group?.edges.orEmpty().mapNotNull { edge ->
        val user = edge.item ?: return@mapNotNull null
        val login = user.login ?: return@mapNotNull null
        ChannelResult(
            login, user.displayName ?: login, user.profileImageURL, user.primaryColorHex?.takeIf { it.isNotBlank() },
            user.stream?.viewersCount, user.stream?.game?.displayName,
        )
    }

    private fun categoriesOf(group: Group<GameNodeJson>?): List<Category> = group?.edges.orEmpty().mapNotNull { edge ->
        edge.item?.toCategory()
    }

    private fun videosOf(group: Group<VideoNodeJson>?): List<Video> = group?.edges.orEmpty().mapNotNull { edge ->
        val v = edge.item ?: return@mapNotNull null
        val login = v.owner?.login ?: return@mapNotNull null
        v.toVideo(login, v.owner.displayName ?: login)
    }

    @Serializable private class SearchResponse(val data: SearchData? = null)
    @Serializable private class SearchData(val searchFor: SearchFor? = null)
    @Serializable private class SearchFor(
        val channels: Group<SearchUser>? = null, val games: Group<GameNodeJson>? = null, val videos: Group<VideoNodeJson>? = null,
    )
    @Serializable private class Group<T>(val cursor: String? = null, val edges: List<Item<T>> = emptyList()) {
        /** The group's own cursor for the next page; blank or missing is the end. */
        fun next(): String? = cursor?.takeIf { it.isNotBlank() }
    }
    @Serializable private class Item<T>(val item: T? = null)
    @Serializable private class SearchUser(
        val login: String? = null, val displayName: String? = null, val profileImageURL: String? = null,
        val primaryColorHex: String? = null, val stream: SearchStream? = null,
    )
    @Serializable private class SearchStream(val viewersCount: Int? = null, val game: SearchStreamGame? = null)
    @Serializable private class SearchStreamGame(val displayName: String? = null)

    internal companion object {
        const val CHANNEL_FIELDS = "... on User { login displayName profileImageURL(width: 150) primaryColorHex " +
            "stream { viewersCount game { displayName } } }"
        const val GAME_FIELDS = "... on Game { name displayName boxArtURL(width: 180, height: 240) viewersCount }"
        const val SEARCHED_VIDEO = "... on Video { $VIDEO_FIELDS owner { login displayName } }"
        const val GROUPS = "channels { cursor edges { item { $CHANNEL_FIELDS } } } " +
            "games { cursor edges { item { $GAME_FIELDS } } } " +
            "videos { cursor edges { item { $SEARCHED_VIDEO } } }"
        const val SEARCH_QUERY = "query Search(\$q: String!) { searchFor(userQuery: \$q, platform: \"web\") { $GROUPS } }"
        const val SEARCH_GROUP_QUERY = "query SearchGroup(\$q: String!, \$index: SearchIndex!, \$cursor: String) { " +
            "searchFor(userQuery: \$q, platform: \"web\", target: { index: \$index, cursor: \$cursor, limit: 30 }) { $GROUPS } }"
    }
}
