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
    override suspend fun search(query: String): SearchResults =
        gql.query(SEARCH_QUERY, buildJsonObject { put("q", query) }, withAuth = false) { data: SearchData -> data.searchFor?.toResults() }
            ?: SearchResults(emptyList(), emptyList())

    private fun SearchFor.toResults(): SearchResults {
        val channels = channelPage().orEmpty()
        val categories = categoryPage().orEmpty()
        val videos = videoPage().orEmpty()
        val more = SearchGroup.entries.filterTo(linkedSetOf()) { group ->
            when (group) {
                SearchGroup.Channels -> channels
                SearchGroup.Categories -> categories
                SearchGroup.Videos -> videos
            }.next != null
        }
        return SearchResults(channels.items, categories.items, videos.items, more)
    }

    override suspend fun channels(query: String, cursor: String?): Page<ChannelResult> = group(query, SearchGroup.Channels, cursor) { it.channelPage() }

    override suspend fun categories(query: String, cursor: String?): Page<Category> = group(query, SearchGroup.Categories, cursor) { it.categoryPage() }

    override suspend fun videos(query: String, cursor: String?): Page<Video> = group(query, SearchGroup.Videos, cursor) { it.videoPage() }

    private suspend fun <T> group(query: String, group: SearchGroup, cursor: String?, page: (SearchFor) -> Page<T>?): Page<T> {
        val variables = buildJsonObject {
            put("q", query)
            put("index", group.twitch)
            cursor?.let { put("cursor", it) }
        }
        return gql.query(SEARCH_GROUP_QUERY, variables, withAuth = false) { data: SearchData -> data.searchFor?.let(page) }.orEmpty()
    }

    private fun SearchFor.channelPage(): Page<ChannelResult>? = channels?.page { user ->
        user.login?.let { login ->
            ChannelResult(
                login, user.displayName ?: login, user.profileImageURL, user.primaryColorHex?.takeIf { it.isNotBlank() },
                user.stream?.viewersCount, user.stream?.game?.displayName,
            )
        }
    }

    private fun SearchFor.categoryPage(): Page<Category>? = games?.page { it.toCategory() }

    private fun SearchFor.videoPage(): Page<Video>? = videos?.page { it.toOwnedVideo() }

    @Serializable private class SearchData(val searchFor: SearchFor? = null)
    @Serializable private class SearchFor(
        val channels: Group<SearchUser>? = null, val games: Group<GameNodeJson>? = null, val videos: Group<VideoNodeJson>? = null,
    )
    @Serializable private class Group<T>(val cursor: String? = null, val edges: List<Item<T>> = emptyList()) {
        /** The items [item] makes of this group's (null drops one), and its own cursor for the next page; blank or missing is the end. */
        fun <R> page(item: (T) -> R?): Page<R> = Page(edges.mapNotNull { edge -> edge.item?.let(item) }, cursor?.takeIf { it.isNotBlank() })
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
