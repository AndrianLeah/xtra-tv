package io.github.andrianleah.xtratv.core.twitch

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl

/** A clip's video file, signed; null when the clip is gone. */
fun interface ClipPlaybackSource {
    suspend fun clipUrl(slug: String): String?
}

/** Clips are plain MP4 files: the best quality's URL with the clip token's `sig` and `token` added. */
class ClipPlaybackQueries(private val gql: GqlClient) : ClipPlaybackSource {
    override suspend fun clipUrl(slug: String): String? {
        val clip = gqlJson.decodeFromString<ClipResponse>(gql.query(CLIP_QUERY, buildJsonObject { put("slug", slug) })).data?.clip ?: return null
        val best = clip.videoQualities.orEmpty().filter { it.sourceURL != null }.maxByOrNull { it.quality?.toIntOrNull() ?: 0 } ?: return null
        val token = clip.playbackAccessToken ?: return null
        return best.sourceURL!!.toHttpUrl().newBuilder()
            .addQueryParameter("sig", token.signature)
            .addQueryParameter("token", token.value)
            .build().toString()
    }

    @Serializable private class ClipResponse(val data: ClipData? = null)
    @Serializable private class ClipData(val clip: ClipJson? = null)
    @Serializable private class ClipJson(val videoQualities: List<Quality>? = null, val playbackAccessToken: Token? = null)
    @Serializable private class Quality(val quality: String? = null, val frameRate: Double? = null, val sourceURL: String? = null)
    @Serializable private class Token(val signature: String, val value: String)

    companion object {
        const val CLIP_QUERY = "query Clip(\$slug: ID!) { clip(slug: \$slug) { videoQualities { quality frameRate sourceURL } " +
            "playbackAccessToken(params: { platform: \"web\", playerType: \"site\" }) { signature value } } }"
    }
}
