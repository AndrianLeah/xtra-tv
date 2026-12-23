package io.github.andrianleah.xtratv.core.watch

import io.github.andrianleah.xtratv.core.network.fetch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Base64

/**
 * Reports minutes watched to Twitch's spade address, as the original Xtra does (`PlayerRepository.sendMinuteWatched`,
 * `WatchCreditTelemetry`): the address is read from the channel's page (or its settings script) and kept for the
 * playback session; a failed report looks for it again once.
 */
class SpadeReporter(
    private val http: OkHttpClient,
    private val pageUrl: (login: String) -> String = { "https://www.twitch.tv/$it" },
    private val trusted: (HttpUrl) -> Boolean = ::isTwitch,
) : MinuteReporter {
    private var cached: String? = null

    /** Off the caller's thread: a channel's page is hundreds of kilobytes to look through. */
    override suspend fun report(minute: MinuteWatched): Boolean = withContext(Dispatchers.IO) {
        val known = cached
        val url = known ?: discover(minute.login)?.also { cached = it } ?: return@withContext false
        if (post(url, minute)) return@withContext true
        cached = null
        if (known == null) return@withContext false
        val again = discover(minute.login) ?: return@withContext false
        post(again, minute).also { if (it) cached = again }
    }

    /** Forgets the address: called when a playback session ends. */
    override fun forget() {
        cached = null
    }

    private suspend fun discover(login: String): String? {
        val page = get(pageUrl(login))?.unescaped() ?: return null
        spade(page)?.let { return it }
        val settings = SETTINGS.find(page)?.value ?: return null
        return get(settings)?.unescaped()?.let(::spade)
    }

    /** The first address that is Twitch's: the page also holds what the streamer wrote. */
    private fun spade(text: String): String? =
        SPADE.findAll(text).map { it.groupValues[1] }.firstOrNull { url -> url.toHttpUrlOrNull()?.let(trusted) == true }

    private fun String.unescaped() = replace("\\/", "/")

    private suspend fun get(url: String): String? = try {
        http.fetch(Request.Builder().url(url).build()).takeIf { it.ok }?.text
    } catch (_: IOException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private suspend fun post(url: String, minute: MinuteWatched): Boolean = try {
        val body = "data=" + Base64.getEncoder().encodeToString(event(minute).toByteArray())
        http.fetch(Request.Builder().url(url).post(body.toRequestBody(FORM)).build()).ok
    } catch (_: IOException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }

    private fun event(minute: MinuteWatched): String = buildJsonArray {
        addJsonObject {
            put("event", "minute-watched")
            putJsonObject("properties") {
                put("broadcast_id", minute.broadcastId)
                put("channel_id", minute.channelId)
                put("channel", minute.login)
                put("client_time", CLIENT_TIME.format(Instant.ofEpochMilli(minute.clientTimeMs)))
                put("game", minute.game.orEmpty())
                put("game_id", minute.gameId.orEmpty())
                put("hidden", false)
                put("is_live", true)
                put("live", true)
                put("logged_in", true)
                put("location", "channel")
                put("minutes_logged", minute.minutesLogged)
                put("muted", false)
                put("player", "site")
                put("seconds_offset", minute.secondsOffset)
                put("user_id", minute.userId)
            }
        }
    }.toString()

    private companion object {
        val FORM = "application/x-www-form-urlencoded".toMediaType()
        val SPADE = Regex("""(?i)["']?(?:spadeUrl|spade_url|beacon_url)["']?\s*:\s*["'](https?://[^"'\s<>]+)["']""")
        val SETTINGS = Regex("""https://(?:static\.twitchcdn\.net|assets\.twitch\.tv)/config/settings[^"'\\\s<>]*\.js(?:\?[^"'\\\s<>]*)?""", RegexOption.IGNORE_CASE)
        val CLIENT_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)
    }
}

/** Twitch's own address, over https: the only place who watches what may go. */
internal fun isTwitch(url: HttpUrl): Boolean = url.isHttps && (url.host == "twitch.tv" || url.host.endsWith(".twitch.tv"))
