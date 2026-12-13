package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Clip
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl

/** A clip ready to play: its signed video file, what it is, and its channel's avatar and colour. */
data class ClipPlayback(val url: String, val clip: Clip, val avatarUrl: String?, val colorHex: String?)

/** A clip to play; null when the clip is gone. */
fun interface ClipPlaybackSource {
    suspend fun clip(slug: String): ClipPlayback?
}

/**
 * Clips are plain MP4 files: the best quality's URL with the clip token's `sig` and `token` added, and the clip's
 * details from the same query (checked against Twitch on 2026-12-13).
 */
class ClipPlaybackQueries(private val gql: GqlClient) : ClipPlaybackSource {
    override suspend fun clip(slug: String): ClipPlayback? {
        val clip = gqlJson.decodeFromString<ClipResponse>(gql.query(CLIP_QUERY, buildJsonObject { put("slug", slug) })).data?.clip ?: return null
        val best = clip.videoQualities.orEmpty().filter { it.sourceURL != null }.maxByOrNull { it.quality?.toIntOrNull() ?: 0 } ?: return null
        val token = clip.playbackAccessToken ?: return null
        val url = best.sourceURL!!.toHttpUrl().newBuilder()
            .addQueryParameter("sig", token.signature)
            .addQueryParameter("token", token.value)
            .build().toString()
        val caster = clip.broadcaster
        val login = caster?.login.orEmpty()
        return ClipPlayback(
            url = url,
            clip = Clip(
                slug = clip.slug ?: slug, title = clip.title.orEmpty(), durationSeconds = clip.durationSeconds ?: 0, views = clip.viewCount ?: 0,
                clipper = clip.curator?.displayName, thumbnailUrl = null, createdAt = clip.createdAt,
                channelLogin = login, channelName = caster?.displayName ?: login,
            ),
            avatarUrl = caster?.profileImageURL,
            colorHex = caster?.primaryColorHex?.takeIf { it.isNotBlank() },
        )
    }

    @Serializable private class ClipResponse(val data: ClipData? = null)
    @Serializable private class ClipData(val clip: ClipJson? = null)
    @Serializable private class ClipJson(
        val slug: String? = null,
        val title: String? = null,
        val durationSeconds: Int? = null,
        val viewCount: Int? = null,
        val createdAt: String? = null,
        val curator: Curator? = null,
        val broadcaster: Caster? = null,
        val videoQualities: List<Quality>? = null,
        val playbackAccessToken: Token? = null,
    )
    @Serializable private class Curator(val displayName: String? = null)
    @Serializable private class Caster(
        val id: String? = null, val login: String? = null, val displayName: String? = null,
        val profileImageURL: String? = null, val primaryColorHex: String? = null,
    )
    @Serializable private class Quality(val quality: String? = null, val frameRate: Double? = null, val sourceURL: String? = null)
    @Serializable private class Token(val signature: String, val value: String)

    companion object {
        const val CLIP_QUERY = "query Clip(\$slug: ID!) { clip(slug: \$slug) { slug title durationSeconds viewCount createdAt curator { displayName } " +
            "broadcaster { id login displayName profileImageURL(width: 70) primaryColorHex } videoQualities { quality frameRate sourceURL } " +
            "playbackAccessToken(params: { platform: \"web\", playerType: \"site\" }) { signature value } } }"
    }
}
