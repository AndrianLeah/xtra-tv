package io.github.andrianleah.xtratv.core.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** 7TV v3, with Xtra's rule for zero-width emotes (`flags == 1` on the emote in the set). */
class SevenTvProvider(
    private val http: OkHttpClient,
    private val base: HttpUrl = "https://7tv.io/".toHttpUrl(),
) : EmoteProvider {
    override val source = EmoteSource.SevenTv
    override val priority = 0

    override suspend fun global(): List<Emote> =
        emoteJson.decodeFromString<StvSet>(http.getText(base.resolve("v3/emote-sets/global").toString()) ?: "{}").emotes.mapNotNull(::map)

    override suspend fun channel(channelId: String): List<Emote> {
        val text = http.getText(base.resolve("v3/users/twitch/$channelId").toString()) ?: return emptyList()
        return emoteJson.decodeFromString<StvUser>(text).emoteSet?.emotes.orEmpty().mapNotNull(::map)
    }

    private fun map(emote: StvEmote): Emote? {
        val name = emote.name?.takeIf { it.isNotBlank() } ?: return null
        val host = emote.data?.host?.url?.takeIf { it.isNotBlank() } ?: return null
        return Emote(name, "https:$host/2x.webp", emote.data.animated == true, emote.flags == 1, source)
    }

    @Serializable private class StvSet(val emotes: List<StvEmote> = emptyList())
    @Serializable private class StvUser(@SerialName("emote_set") val emoteSet: StvSet? = null)
    @Serializable private class StvEmote(val name: String? = null, val flags: Int = 0, val data: StvData? = null)
    @Serializable private class StvData(val animated: Boolean? = null, val host: StvHost? = null)
    @Serializable private class StvHost(val url: String? = null)
}
