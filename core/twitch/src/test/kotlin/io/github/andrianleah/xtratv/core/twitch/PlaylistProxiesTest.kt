package io.github.andrianleah.xtratv.core.twitch

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistProxiesTest {
    private val proxies = PlaylistProxies()

    @Test
    fun theFourWorkingHostsInOrder() {
        assertEquals(
            listOf("proxy:eu.luminous.dev", "proxy:eu2.luminous.dev", "proxy:twitch-al.nadeko.net", "proxy:as.luminous.dev"),
            proxies.types,
        )
    }

    /** Global Constraints: a proxy receives the channel name and nothing else. */
    @Test
    fun urlCarriesOnlyTheChannelAndPlaylistOptions() {
        val url = proxies.masterUrl("proxy:eu.luminous.dev", "Summit1G")
        assertEquals(
            "https://eu.luminous.dev/live/summit1g?allow_source=true&allow_audio_only=true&fast_bread=true&supported_codecs=h264",
            url,
        )
        val names = url!!.toHttpUrl().queryParameterNames
        assertTrue(names.toString(), names.none { it in setOf("token", "sig", "device", "device_id", "p") })
    }

    @Test
    fun theTvsCodecsAreAskedFor() {
        val url = PlaylistProxies(codecs = "h265,h264").masterUrl("proxy:eu2.luminous.dev", "lirik")!!.toHttpUrl()
        assertEquals("h265,h264", url.queryParameter("supported_codecs"))
    }

    @Test
    fun unknownTypeIsNotAProxy() {
        assertNull(proxies.masterUrl("site", "x"))
        assertNull(proxies.masterUrl("proxy:elsewhere.test", "x"))
    }
}
