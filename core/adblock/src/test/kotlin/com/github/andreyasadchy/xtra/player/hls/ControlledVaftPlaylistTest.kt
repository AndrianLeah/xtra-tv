package com.github.andreyasadchy.xtra.player.hls

import android.net.Uri
import androidx.media3.common.Format
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.ConcurrentHashMap

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ControlledVaftPlaylistTest {
    private val primaryUri = Uri.parse("https://primary.test/chunked/index.m3u8")
    private val network = FakeNetwork()
    private val events = mutableListOf<String>()
    private val splicer = ControlledVaftPlaylist(
        network = network,
        candidates = CandidateMasterSource { _, type -> "https://cand.test/$type/master.m3u8" },
        channel = "fixture",
        formats = ConcurrentHashMap<String, Format>().apply {
            put(primaryUri.toString(), Format.Builder().setHeight(1080).setWidth(1920).setFrameRate(60f)
                .setCodecs("avc1.640028").setAverageBitrate(6_000_000).build())
        },
        log = AdLog { name, _ -> synchronized(events) { events += name } },
        clock = System::currentTimeMillis,
    )

    init {
        network.playlists["master.m3u8"] = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,FRAME-RATE=30,CODECS="avc1.4d401f"
            replacement.m3u8
        """.trimIndent()
    }

    @After
    fun tearDown() = splicer.close()

    private fun publish(raw: String): HlsMediaPlaylist =
        splicer.transform(primaryUri, parse(raw, primaryUri), raw) as HlsMediaPlaylist

    private fun awaitPublication(raw: String, predicate: (HlsMediaPlaylist) -> Boolean): HlsMediaPlaylist {
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline) {
            val result = try { publish(raw) } catch (_: ControlledVaftPlaylist.WaitingForVerifiedMediaException) { null }
            if (result != null && predicate(result)) return result
            Thread.sleep(50)
        }
        error("expected publication was not reached; events=$events")
    }

    private val HlsMediaPlaylist.urls get() = segments.map { it.url }

    @Test
    fun cleanPlaylistPassesThrough() {
        val published = publish(media(10..14))

        assertEquals(5, published.segments.size)
        assertTrue(published.urls.toString(), published.urls.all { it.startsWith("https://primary.test/") })
    }

    @Test
    fun adTailIsReplacedByCleanCandidate() {
        publish(media(10..14))
        network.playlists["replacement.m3u8"] = media(10..17)

        val published = awaitPublication(media(10..17, ads = setOf(15, 16, 17))) {
            it.segments.last().url.startsWith("https://cand.test/")
        }

        assertTrue(published.urls.toString(), published.urls.none { "vaft" in it })
        assertTrue(published.segments.last().relativeDiscontinuitySequence > 0)
        assertTrue(events.toString(), "blocked_tail" in events && "alternate_active" in events)
    }

    @Test
    fun preRollIsReplacedByCleanCandidate() {
        network.playlists["replacement.m3u8"] = media(10..14)

        val published = awaitPublication(media(10..14, ads = (10..14).toSet())) {
            it.segments.isNotEmpty() && it.segments.last().url.startsWith("https://cand.test/")
        }

        assertTrue(published.urls.toString(), published.urls.none { "vaft" in it })
        assertTrue(events.toString(), "alternate_active" in events)
    }

    @Test
    fun waitsWhenEveryCandidateIsBlocked() {
        network.playlists["replacement.m3u8"] = media(10..14, ads = (10..14).toSet())
        val raw = media(10..14, ads = (10..14).toSet())
        val until = System.currentTimeMillis() + 1_500
        while (System.currentTimeMillis() < until) {
            try {
                val published = publish(raw)
                fail("published while every source had ads: ${published.urls}")
            } catch (_: ControlledVaftPlaylist.WaitingForVerifiedMediaException) {
                Thread.sleep(50)
            }
        }
        assertTrue(events.toString(), "waiting" in events)
    }

    @Test
    fun returnsToPrimaryWhenClean() {
        publish(media(10..14))
        network.playlists["replacement.m3u8"] = media(10..17)
        awaitPublication(media(10..17, ads = setOf(15, 16, 17))) { it.segments.last().url.startsWith("https://cand.test/") }
        network.playlists["replacement.m3u8"] = media(12..21)

        val published = awaitPublication(media(12..21, ads = setOf(15, 16, 17))) {
            it.segments.last().url == "https://primary.test/chunked/s21.ts"
        }

        assertTrue(published.urls.toString(), published.urls.none { "vaft" in it })
        assertTrue(events.toString(), "primary_restored" in events)
    }
}
