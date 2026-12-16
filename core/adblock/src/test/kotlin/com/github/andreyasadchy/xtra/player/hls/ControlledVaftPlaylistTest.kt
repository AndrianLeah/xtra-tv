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

    /** Moves the splicers' clock forward, to expire caches. */
    @Volatile private var clockOffsetMs = 0L

    /** Device ids each splicer passed to its candidate source. */
    private val deviceIds = ConcurrentHashMap<ControlledVaftPlaylist, MutableSet<String>>()

    /** Player types each splicer asked its candidate source for, in order. */
    private val askedTypes = ConcurrentHashMap<ControlledVaftPlaylist, MutableList<String>>()

    private fun newSplicer(proxyTypes: () -> List<String> = { emptyList() }): ControlledVaftPlaylist {
        lateinit var created: ControlledVaftPlaylist
        created = ControlledVaftPlaylist(
            network = network,
            candidates = CandidateMasterSource { _, type, deviceId ->
                deviceIds.getOrPut(created) { ConcurrentHashMap.newKeySet() } += deviceId
                askedTypes.getOrPut(created) { java.util.Collections.synchronizedList(mutableListOf()) } += type
                "https://cand.test/$type/${candidateMaster(type)}"
            },
            channel = "fixture",
            formats = ConcurrentHashMap<String, Format>().apply {
                put(primaryUri.toString(), Format.Builder().setHeight(1080).setWidth(1920).setFrameRate(60f)
                    .setCodecs("avc1.640028").setAverageBitrate(6_000_000).build())
            },
            log = AdLog { name, _ -> synchronized(events) { events += name } },
            clock = { System.currentTimeMillis() + clockOffsetMs },
            proxyTypes = proxyTypes,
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

    // The next five tests port thiscallnet's ControlledVaftPlaylistInstrumentedTest additions in ab820b2c1 (#673).

    private fun liveSequence(raw: String, gapAt: Int? = null): String =
        raw.replace("#EXTM3U", "#EXTM3U\n#EXT-X-TWITCH-LIVE-SEQUENCE:10")
            .let { if (gapAt == null) it else it.replace("s$gapAt.ts", "#EXT-X-GAP\ns$gapAt.ts") }

    private fun startTimeOf(segment: Int) = EPOCH_US + segment * 2_000_000L

    @Test
    fun matchingLiveSequenceAndClockAvoidFingerprintReads() {
        network.playlists["replacement.m3u8"] = liveSequence(media(10..14)).replace(".ts", "-backup.ts")
        publish(liveSequence(media(10..12)))

        val published = awaitPublication(liveSequence(media(10..14, ads = setOf(13, 14)))) { it.segments.size == 5 }

        assertTrue(published.urls.toString(), published.segments.last().url.endsWith("s14-backup.ts"))
        assertEquals("segment reads", 0, network.opened { it.endsWith(".ts") })
    }

    @Test
    fun liveSequenceCannotUseAGapOnEitherSideAsAnOverlap() {
        // Only segment 12 overlaps; with a gap on either side the clocks alone must not anchor.
        for (incomingGap in listOf(true, false)) {
            network.opens.clear()
            network.playlists["replacement.m3u8"] =
                liveSequence(media(10..14), gapAt = 12.takeIf { incomingGap }).replace(".ts", "-backup.ts")
            val target = newSplicer()
            try {
                publish(liveSequence(media(10..12), gapAt = 12.takeIf { !incomingGap }), target)
                awaitPublication(liveSequence(media(10..14, ads = setOf(13, 14)), gapAt = 12.takeIf { !incomingGap }), target) {
                    it.segments.size == 5
                }
                assertTrue("incomingGap=$incomingGap", network.opened { it.endsWith(".ts") } > 0)
            } finally {
                target.close()
            }
        }
    }

    @Test
    fun audioFirstCodecListRejectsAv1AndFindsAvc() {
        network.playlists["master.m3u8"] = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080,CODECS="mp4a.40.2,av01.0.08M.08"
            incompatible.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,CODECS="mp4a.40.2,avc1.4d401f"
            compatible.m3u8
        """.trimIndent()
        network.fallback = media(10..14)
        publish(media(10..12))

        awaitPublication(media(10..14, ads = setOf(13, 14))) { it.segments.size == 5 }

        assertEquals(720, splicer.formatAt(startTimeOf(14) + 1_000_000)?.height)
    }

    @Test
    fun warmRouteRefreshesMediaEvenAfterTheMasterChanges() {
        network.playlists["replacement.m3u8"] = media(10..14)
        publish(media(10..12))
        awaitPublication(media(10..14, ads = setOf(13, 14))) { it.segments.size == 5 }
        awaitPublication(media(10..16)) { it.segments.size == 7 }
        network.playlists["master.m3u8"] = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=1280x720,CODECS="avc1.4d401f"
            offline.m3u8
        """.trimIndent()
        network.failures += "offline.m3u8"
        network.playlists["replacement.m3u8"] = media(10..18)
        clockOffsetMs = 11_000 // the cached candidate masters expire

        val published = awaitPublication(media(10..18, ads = setOf(17, 18))) { it.segments.size == 9 }

        assertTrue(published.urls.toString(), published.segments.last().url.let { it.startsWith("https://cand.test/") && it.endsWith("/s18.ts") })
    }

    @Test
    fun blocked1440RenditionIsNotImmediatelyRetriedByQualityRefresh() {
        splicer.setAlternateQualityLimit(1440, 60f)
        network.playlists["master.m3u8"] = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=9000000,RESOLUTION=2560x1440,FRAME-RATE=60,CODECS="avc1.640032"
            high.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=6000000,RESOLUTION=1920x1080,FRAME-RATE=60,CODECS="avc1.640028"
            lower.m3u8
        """.trimIndent()
        network.playlists["high.m3u8"] = media(10..14, ads = (10..14).toSet())
        network.fallback = media(10..14)
        publish(media(10..12))

        awaitPublication(media(10..14, ads = setOf(13, 14))) { it.segments.size == 5 }

        assertEquals(1080, splicer.formatAt(startTimeOf(14) + 1_000_000)?.height)
        assertTrue(network.opened { it == "high.m3u8" } > 0)
        network.fallback = media(10..16)
        awaitPublication(media(10..16, ads = (13..16).toSet())) { it.segments.size == 7 }
        // Each player type may try the high rung once, the delayed backups included.
        assertTrue(network.opened { it == "high.m3u8" }.toString(),
            network.opened { it == "high.m3u8" } <= ControlledVaftPlaylist.PLAYER_TYPES.size - 1)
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

    private fun asked(target: ControlledVaftPlaylist): List<String> = askedTypes[target]?.let { synchronized(it) { it.toList() } }.orEmpty()

    /** Proxies are the last candidates, and only for a playback that switched them on (Plan 7). */
    @Test
    fun proxiesAreAskedOnlyWhenSwitchedOn() {
        network.playlists["replacement.m3u8"] = media(10..14, ads = (10..14).toSet())
        val preRoll = media(10..14, ads = (10..14).toSet())
        val withProxies = newSplicer { listOf("proxy:a") }
        try {
            val until = System.currentTimeMillis() + 3_000
            while (System.currentTimeMillis() < until && "proxy:a" !in asked(withProxies)) {
                val _ = runCatching { publish(preRoll) }
                val _ = runCatching { publish(preRoll, withProxies) }
                Thread.sleep(50)
            }

            assertTrue(asked(splicer).toString(), asked(splicer).none { it.startsWith("proxy:") })
            val order = asked(withProxies)
            val proxyAt = order.indexOf("proxy:a")
            assertTrue(order.toString(), proxyAt >= 0)
            val twitchTypes = ControlledVaftPlaylist.PLAYER_TYPES.drop(1)
            assertTrue(order.toString(), twitchTypes.all { it in order.subList(0, proxyAt) })
        } finally {
            withProxies.close()
        }
    }

    @Test
    fun aCleanProxyReplacesTheAdWhenEveryTwitchTypeHasIt() {
        network.playlists["replacement.m3u8"] = media(10..14, ads = (10..14).toSet())
        network.playlists["proxy-master.m3u8"] = network.playlists.getValue("master.m3u8").replace("replacement.m3u8", "proxy.m3u8")
        network.playlists["proxy.m3u8"] = media(10..14)
        candidateMaster = { type -> if (type.startsWith("proxy:")) "proxy-master.m3u8" else "master.m3u8" }
        val withProxies = newSplicer { listOf("proxy:a") }
        try {
            val published = awaitPublication(media(10..14, ads = (10..14).toSet()), withProxies) {
                it.segments.isNotEmpty() && it.segments.last().url.startsWith("https://cand.test/proxy:a/")
            }

            assertTrue(published.urls.toString(), published.urls.none { "vaft" in it })
            assertTrue(withProxies.isWaiting().not())
        } finally {
            withProxies.close()
        }
    }
}
