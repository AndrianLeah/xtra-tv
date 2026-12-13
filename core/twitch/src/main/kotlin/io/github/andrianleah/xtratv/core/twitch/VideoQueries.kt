package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.core.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** One past broadcast with its channel's id, avatar and colour (the chat replay needs the id), and its seek previews. */
data class VideoDetails(
    val video: Video,
    val channelId: String,
    val avatarUrl: String?,
    val colorHex: String?,
    val seekPreviewsUrl: String?,
)

/** A past broadcast's details; null when it does not exist (deleted, or expired). */
fun interface VideoDetailsSource {
    suspend fun video(id: String): VideoDetails?
}

/** The seek previews behind a `seekPreviewsURL`; null when there are none. */
fun interface StoryboardSource {
    suspend fun storyboard(url: String): Storyboard?
}

/** A past broadcast's details (plain query, checked against Twitch on 2026-12-13) and its storyboard index. */
class VideoQueries(private val gql: GqlClient, private val http: OkHttpClient) : VideoDetailsSource, StoryboardSource {
    override suspend fun video(id: String): VideoDetails? {
        val v = gqlJson.decodeFromString<VideoResponse>(gql.query(VIDEO_QUERY, buildJsonObject { put("id", id) })).data?.video ?: return null
        val owner = v.owner ?: return null
        val login = owner.login ?: return null
        return VideoDetails(
            video = Video(v.id ?: id, v.title.orEmpty(), v.lengthSeconds ?: 0, v.createdAt, v.viewCount ?: 0, null, login, owner.displayName ?: login),
            channelId = owner.id.orEmpty(),
            avatarUrl = owner.profileImageURL,
            colorHex = owner.primaryColorHex?.takeIf { it.isNotBlank() },
            seekPreviewsUrl = v.seekPreviewsURL?.takeIf { it.isNotBlank() },
        )
    }

    /** The sharpest sheets ("high": 220×124 frames, 5×10 a sheet); each image is named relative to the index. */
    override suspend fun storyboard(url: String): Storyboard? {
        val text = withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url(url).get().build()).execute().use { if (it.isSuccessful) it.body.string() else null }
        } ?: return null
        val boards = gqlJson.decodeFromString<List<BoardJson>>(text).filter { it.images.isNotEmpty() && it.cols > 0 && it.rows > 0 }
        val best = boards.maxByOrNull { it.width } ?: return null
        val base = url.toHttpUrl()
        return Storyboard(
            images = best.images.mapNotNull { base.resolve(it)?.toString() },
            cols = best.cols, rows = best.rows, width = best.width, height = best.height,
            intervalSeconds = best.interval, count = best.count,
        )
    }

    @Serializable private class VideoResponse(val data: VideoData? = null)
    @Serializable private class VideoData(val video: VideoJson? = null)
    @Serializable private class VideoJson(
        val id: String? = null, val title: String? = null, val lengthSeconds: Int? = null, val createdAt: String? = null,
        val viewCount: Int? = null, val seekPreviewsURL: String? = null, val owner: Owner? = null,
    )
    @Serializable private class Owner(
        val id: String? = null, val login: String? = null, val displayName: String? = null,
        val profileImageURL: String? = null, val primaryColorHex: String? = null,
    )
    @Serializable private class BoardJson(
        val count: Int = 0, val width: Int = 0, val height: Int = 0, val rows: Int = 0, val cols: Int = 0,
        val interval: Int = 0, val images: List<String> = emptyList(),
    )

    companion object {
        const val VIDEO_QUERY = "query Video(\$id: ID!) { video(id: \$id) { id title lengthSeconds createdAt viewCount seekPreviewsURL " +
            "owner { id login displayName profileImageURL(width: 70) primaryColorHex } } }"
    }
}
