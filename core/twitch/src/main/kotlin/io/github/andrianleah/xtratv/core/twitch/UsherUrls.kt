package io.github.andrianleah.xtratv.core.twitch

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Builds the multivariant playlist URL of a live channel, as Xtra's PlayerRepository does. */
object UsherUrls {
    val DEFAULT_BASE: HttpUrl = "https://usher.ttvnw.net/".toHttpUrl()

    fun live(
        login: String,
        token: PlaybackToken,
        random: Int,
        supportedCodecs: String = "h264",
        base: HttpUrl = DEFAULT_BASE,
    ): String = base.newBuilder()
        .addPathSegments("api/v2/channel/hls/$login.m3u8")
        .addQueryParameter("allow_source", "true")
        .addQueryParameter("allow_audio_only", "true")
        .addQueryParameter("p", random.toString())
        .addQueryParameter("sig", token.signature)
        .addQueryParameter("supported_codecs", supportedCodecs)
        .addQueryParameter("token", token.value)
        .build()
        .toString()

    /** A past broadcast's multivariant playlist. */
    fun vod(videoId: String, token: PlaybackToken, random: Int, supportedCodecs: String = "h264", base: HttpUrl = DEFAULT_BASE): String =
        base.newBuilder()
            .addPathSegments("vod/$videoId.m3u8")
            .addQueryParameter("allow_source", "true")
            .addQueryParameter("p", random.toString())
            .addQueryParameter("sig", token.signature)
            .addQueryParameter("supported_codecs", supportedCodecs)
            .addQueryParameter("token", token.value)
            .build()
            .toString()
}
