package io.github.andrianleah.xtratv.core.chat

import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** BetterTTV, with Xtra's rules (`PlayerRepository.parseBTTVEmotes`). */
class BttvProvider(
    private val http: OkHttpClient,
    private val base: HttpUrl = "https://api.betterttv.net/".toHttpUrl(),
) : EmoteProvider {
    override val source = EmoteSource.Bttv
    override val priority = 1

    override suspend fun global(): List<Emote> =
        emoteJson.decodeFromString<List<BttvEmote>>(http.getText(base.resolve("3/cached/emotes/global").toString()) ?: "[]").mapNotNull(::map)

    override suspend fun channel(channelId: String): List<Emote> {
        val text = http.getText(base.resolve("3/cached/users/twitch/$channelId").toString()) ?: return emptyList()
        val user = emoteJson.decodeFromString<BttvUser>(text)
        return (user.channelEmotes + user.sharedEmotes).mapNotNull(::map)
    }

    private fun map(emote: BttvEmote): Emote? {
        val id = emote.id?.takeIf { it.isNotBlank() } ?: return null
        val name = emote.code?.takeIf { it.isNotBlank() } ?: return null
        return Emote(name, "https://cdn.betterttv.net/emote/$id/2x", emote.animated == true, emote.modifier == true || name in LEGACY_MODIFIERS, source)
    }

    @Serializable private class BttvEmote(val id: String? = null, val code: String? = null, val animated: Boolean? = null, val modifier: Boolean? = null)
    @Serializable private class BttvUser(val channelEmotes: List<BttvEmote> = emptyList(), val sharedEmotes: List<BttvEmote> = emptyList())

    private companion object {
        /** BetterTTV's old modifier emotes, zero-width though the API does not say so (Xtra's list). */
        val LEGACY_MODIFIERS = setOf("IceCold", "SoSnowy", "SantaHat", "TopHat", "CandyCane", "ReinDeer", "cvHazmat", "cvMask")
    }
}
