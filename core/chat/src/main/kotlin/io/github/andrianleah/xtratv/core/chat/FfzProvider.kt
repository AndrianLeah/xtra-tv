package io.github.andrianleah.xtratv.core.chat

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient

/** FrankerFaceZ: the global default sets and the channel's room set. Its modifier emotes (ffzX, ffzY, ffzW, ffzCursed) carry [FfzEffects] flags. */
class FfzProvider(
    private val http: OkHttpClient,
    private val base: HttpUrl = "https://api.frankerfacez.com/".toHttpUrl(),
) : EmoteProvider {
    override val source = EmoteSource.Ffz
    override val priority = 2

    override suspend fun global(): List<Emote> {
        val global = emoteJson.decodeFromString<FfzGlobal>(http.getText(base.resolve("v1/set/global").toString()) ?: "{}")
        return global.defaultSets.flatMap { id -> global.sets[id.toString()]?.emoticons.orEmpty() }.mapNotNull(::map)
    }

    override suspend fun channel(channelId: String): List<Emote> {
        val text = http.getText(base.resolve("v1/room/id/$channelId").toString()) ?: return emptyList()
        val room = emoteJson.decodeFromString<FfzRoom>(text)
        return room.sets[room.room?.set?.toString()]?.emoticons.orEmpty().mapNotNull(::map)
    }

    private fun map(emote: FfzEmote): Emote? {
        val name = emote.name?.takeIf { it.isNotBlank() } ?: return null
        val animated = emote.animated?.let { it["2"] ?: it["1"] }
        val url = animated ?: emote.urls?.let { it["2"] ?: it["1"] } ?: return null
        // A modifier with no flags still changes the emote before it, so it is never drawn alone.
        val flags = if (emote.modifier == true) (emote.modifierFlags ?: 0).takeIf { it != 0 } ?: FfzEffects.HIDDEN else 0
        return Emote(name, url, animated != null, false, source, flags)
    }

    @Serializable private class FfzGlobal(@SerialName("default_sets") val defaultSets: List<Int> = emptyList(), val sets: Map<String, FfzSet> = emptyMap())
    @Serializable private class FfzRoom(val room: FfzRoomInfo? = null, val sets: Map<String, FfzSet> = emptyMap())
    @Serializable private class FfzRoomInfo(val set: Int? = null)
    @Serializable private class FfzSet(val emoticons: List<FfzEmote> = emptyList())
    @Serializable private class FfzEmote(
        val name: String? = null,
        val urls: Map<String, String>? = null,
        val animated: Map<String, String>? = null,
        val modifier: Boolean? = null,
        @SerialName("modifier_flags") val modifierFlags: Int? = null,
    )
}
