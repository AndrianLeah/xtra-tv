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
    /** Master playlist file each candidate player type is served from. */
    private var candidateMaster: (playerType: String) -> String = { "master.m3u8" }

    /** Device ids each splicer passed to its candidate source. */
    private val deviceIds = ConcurrentHashMap<ControlledVaftPlaylist, MutableSet<String>>()

    private fun newSplicer(): ControlledVaftPlaylist {
        lateinit var created: ControlledVaftPlaylist
        created = ControlledVaftPlaylist(
            network = network,
            candidates = CandidateMasterSource { _, type, deviceId ->
                deviceIds.getOrPut(created) { ConcurrentHashMap.newKeySet() } += deviceId
                "https://cand.test/$type/${candidateMaster(type)}"
            },
            channel = "fixture",
            formats = ConcurrentHashMap<String, Format>().apply {
                put(primaryUri.toString(), Format.Builder().setHeight(1080).setWidth(1920).setFrameRate(60f)
                    .setCodecs("avc1.640028").setAverageBitrate(6_000_000).build())
            },
            log = AdLog { name, _ -> synchronized(events) { events += name } },
            clock = System::currentTimeMillis,
        )
        return created
    }

    private val splicer = newSplicer()

    init {
        network.playlists["master.m3u8"] = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,FRAME-RATE=30,CODECS="avc1.4d401f"
            replacement.m3u8
        """.trimIndent()
    }

    @After
    fun tearDown() = splicer.close()

    private fun publish(raw: String, target: ControlledVaftPlaylist = splicer): HlsMediaPlaylist =
        target.transform(primaryUri, parse(raw, primaryUri), raw) as HlsMediaPlaylist

    private fun awaitPublication(
        raw: String,
        target: ControlledVaftPlaylist = splicer,
        predicate: (HlsMediaPlaylist) -> Boolean,
    ): HlsMediaPlaylist {
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline) {
            val result = try { publish(raw, target) } catch (_: ControlledVaftPlaylist.WaitingForVerifiedMediaException) { null }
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
    fun extraPlayerTypesCoverAnAdOnEveryMainType() {
        network.playlists["replacement.m3u8"] = media(10..14, ads = (10..14).toSet())
        network.playlists["extra-master.m3u8"] = network.playlists.getValue("master.m3u8").replace("replacement.m3u8", "extra.m3u8")
        network.playlists["extra.m3u8"] = media(10..14)
        candidateMaster = { type -> if (type in ControlledVaftPlaylist.EXTRA_PLAYER_TYPES) "extra-master.m3u8" else "master.m3u8" }

        val published = awaitPublication(media(10..14, ads = (10..14).toSet())) {
            it.segments.isNotEmpty() && it.segments.last().url.endsWith("/s14.ts")
        }

        val type = published.segments.last().url.removePrefix("https://cand.test/").substringBefore('/')
        assertTrue(type, type in ControlledVaftPlaylist.EXTRA_PLAYER_TYPES)
    }

    @Test
    fun candidatesShareOneRandomDeviceIdPerPlayback() {
        network.playlists["replacement.m3u8"] = media(10..14)
        val preRoll = media(10..14, ads = (10..14).toSet())
        val other = newSplicer()
        try {
            awaitPublication(preRoll) { it.segments.isNotEmpty() }
            awaitPublication(preRoll, other) { it.segments.isNotEmpty() }

            val first = deviceIds.getValue(splicer)
            val second = deviceIds.getValue(other)
            assertEquals(first.toString(), 1, first.size)
            assertTrue(first.single(), first.single().matches(Regex("[0-9a-f]{32}")))
            assertTrue("a new playback gets a new id", first != second)
        } finally {
            other.close()
        }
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
