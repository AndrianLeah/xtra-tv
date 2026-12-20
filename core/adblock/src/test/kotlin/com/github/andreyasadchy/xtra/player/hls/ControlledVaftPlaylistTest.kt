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

    /** Each event with its fields, in order; guarded by [events]. */
    private val logged = mutableListOf<Pair<String, Map<String, Any?>>>()
    /** Master playlist file each candidate player type is served from. */
    private var candidateMaster: (playerType: String) -> String = { "master.m3u8" }

    /** Moves the splicers' clock forward, to expire caches. */
    @Volatile private var clockOffsetMs = 0L

    /** Device ids each splicer passed to its candidate source. */
    private val deviceIds = ConcurrentHashMap<ControlledVaftPlaylist, MutableSet<String>>()

    /** A player type asked of the candidate source, and when, in milliseconds of a monotonic clock. */
    private data class Ask(val type: String, val atMs: Long)

    /** What each splicer asked its candidate source for, in order. */
    private val askedTypes = ConcurrentHashMap<ControlledVaftPlaylist, MutableList<Ask>>()

    private fun newSplicer(proxyTypes: () -> List<String> = { emptyList() }): ControlledVaftPlaylist {
        lateinit var created: ControlledVaftPlaylist
        created = ControlledVaftPlaylist(
            network = network,
            candidates = CandidateMasterSource { _, type, deviceId ->
                deviceIds.getOrPut(created) { ConcurrentHashMap.newKeySet() } += deviceId
                askedTypes.getOrPut(created) { java.util.Collections.synchronizedList(mutableListOf()) } +=
                    Ask(type, System.nanoTime() / 1_000_000)
                "https://cand.test/$type/${candidateMaster(type)}"
            },
            channel = "fixture",
            formats = ConcurrentHashMap<String, Format>().apply {
                put(primaryUri.toString(), Format.Builder().setHeight(1080).setWidth(1920).setFrameRate(60f)
                    .setCodecs("avc1.640028").setAverageBitrate(6_000_000).build())
            },
            log = AdLog { name, fields -> synchronized(events) { events += name; logged += name to fields } },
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

    /**
     * A published window as text: its media and discontinuity sequences and start time, then each segment's URI,
     * discontinuity and start relative to the window's.
     */
    private fun HlsMediaPlaylist.window(): String = buildString {
        append("sequence=").append(mediaSequence).append(" discontinuity=").append(discontinuitySequence)
            .append(" start=").append(startTimeUs)
        segments.forEach {
            append('\n').append(it.url).append(" +").append(it.relativeDiscontinuitySequence).append(" @").append(it.relativeStartTimeUs)
        }
    }

    /** Guards the ports from thiscallnet (Plan 16): the windows were recorded before them. */
    @Test
    fun aPlaylistReplayedAfterThePortGivesTheSamePublishedWindow() {
        // One player type answers, so the replacement's URIs are the same on every run.
        candidateMaster = { type -> if (type == "popout") "master.m3u8" else "absent.m3u8" }
        // Segment 15 is an ad by its title, 16 and 17 by a date range only.
        val range = "#EXT-X-DATERANGE:ID=\"stitched-ad-16\",CLASS=\"twitch-stitched-ad\"," +
            "START-DATE=\"${isoAt(16)}\",DURATION=4.000"
        val windows = mutableListOf<String>()

        windows += publish(media(10..14)).window()
        network.playlists["replacement.m3u8"] = media(10..17)
        windows += awaitPublication(media(10..17, ads = setOf(15), extraTags = range)) {
            it.segments.last().url.startsWith("https://cand.test/")
        }.window()
        network.playlists["replacement.m3u8"] = media(12..21)
        windows += awaitPublication(media(12..21, ads = setOf(15), extraTags = range)) {
            it.segments.last().url == "https://primary.test/chunked/s21.ts"
        }.window()
        // Past 30 segments the window drops its oldest; a reload that brings nothing new publishes it again.
        val long = media(12..45, ads = setOf(15), extraTags = range)
        windows += publish(long).window()
        windows += publish(long).window()

        // Recorded on e7868ada0, before the ports.
        val before = """
            sequence=10 discontinuity=0 start=1800000020000000
            https://primary.test/chunked/s10.ts +0 @0
            https://primary.test/chunked/s11.ts +0 @2000000
            https://primary.test/chunked/s12.ts +0 @4000000
            https://primary.test/chunked/s13.ts +0 @6000000
            https://primary.test/chunked/s14.ts +0 @8000000
        """.trimIndent()
        val during = before + "\n" + """
            https://cand.test/popout/s15.ts +1 @10000000
            https://cand.test/popout/s16.ts +1 @12000000
            https://cand.test/popout/s17.ts +1 @14000000
        """.trimIndent()
        val after = during + "\n" + """
            https://primary.test/chunked/s18.ts +2 @16000000
            https://primary.test/chunked/s19.ts +2 @18000000
            https://primary.test/chunked/s20.ts +2 @20000000
            https://primary.test/chunked/s21.ts +2 @22000000
        """.trimIndent()
        val trimmed = """
            sequence=16 discontinuity=1 start=1800000032000000
            https://cand.test/popout/s16.ts +0 @0
            https://cand.test/popout/s17.ts +0 @2000000
            https://primary.test/chunked/s18.ts +1 @4000000
            https://primary.test/chunked/s19.ts +1 @6000000
            https://primary.test/chunked/s20.ts +1 @8000000
            https://primary.test/chunked/s21.ts +1 @10000000
            https://primary.test/chunked/s22.ts +1 @12000000
            https://primary.test/chunked/s23.ts +1 @14000000
            https://primary.test/chunked/s24.ts +1 @16000000
            https://primary.test/chunked/s25.ts +1 @18000000
            https://primary.test/chunked/s26.ts +1 @20000000
            https://primary.test/chunked/s27.ts +1 @22000000
            https://primary.test/chunked/s28.ts +1 @24000000
            https://primary.test/chunked/s29.ts +1 @26000000
            https://primary.test/chunked/s30.ts +1 @28000000
            https://primary.test/chunked/s31.ts +1 @30000000
            https://primary.test/chunked/s32.ts +1 @32000000
            https://primary.test/chunked/s33.ts +1 @34000000
            https://primary.test/chunked/s34.ts +1 @36000000
            https://primary.test/chunked/s35.ts +1 @38000000
            https://primary.test/chunked/s36.ts +1 @40000000
            https://primary.test/chunked/s37.ts +1 @42000000
            https://primary.test/chunked/s38.ts +1 @44000000
            https://primary.test/chunked/s39.ts +1 @46000000
            https://primary.test/chunked/s40.ts +1 @48000000
            https://primary.test/chunked/s41.ts +1 @50000000
            https://primary.test/chunked/s42.ts +1 @52000000
            https://primary.test/chunked/s43.ts +1 @54000000
            https://primary.test/chunked/s44.ts +1 @56000000
            https://primary.test/chunked/s45.ts +1 @58000000
        """.trimIndent()
        assertEquals(listOf(before, during, after, trimmed, trimmed), windows)
    }

    private fun asks(target: ControlledVaftPlaylist = splicer): List<Ask> =
        askedTypes[target]?.let { synchronized(it) { it.toList() } }.orEmpty()

    private fun asked(target: ControlledVaftPlaylist): List<String> = asks(target).map { it.type }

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

    // The next four tests port thiscallnet's #692 (e1cc16b4a) as log events: why a copy is turned down, how it recovers.

    private fun logSoFar(): List<Pair<String, Map<String, Any?>>> = synchronized(events) { logged.toList() }

    /** Publishes [raw] until the log so far satisfies [until]; then that log. */
    private fun awaitLog(
        raw: String,
        until: (List<Pair<String, Map<String, Any?>>>) -> Boolean,
    ): List<Pair<String, Map<String, Any?>>> {
        val deadline = System.currentTimeMillis() + 8_000
        while (System.currentTimeMillis() < deadline) {
            val log = logSoFar()
            if (until(log)) return log
            val _ = runCatching { publish(raw) }
            Thread.sleep(50)
        }
        error("expected log was not reached; logged=${logSoFar()}")
    }

    /** The fields of each player type's first `candidate_skipped` event, less its channel and type. */
    private fun List<Pair<String, Map<String, Any?>>>.firstSkips(): Map<String, Map<String, Any?>> =
        filter { it.first == "candidate_skipped" }
            .groupBy { it.second["playerType"] as String }
            .mapValues { (_, skips) -> skips.first().second - "channel" - "playerType" }

    private fun masterOf(rendition: String) = network.playlists.getValue("master.m3u8").replace("replacement.m3u8", rendition)

    @Test
    fun aCopyTurnedDownIsLoggedWithWhy() {
        network.playlists["replacement.m3u8"] = media(10..14, ads = setOf(14))
        network.playlists["media-master.m3u8"] = media(10..14)
        network.playlists["offline-master.m3u8"] = masterOf("offline.m3u8")
        network.failures += "offline.m3u8"
        network.playlists["ranged-master.m3u8"] = masterOf("ranged.m3u8")
        network.playlists["ranged.m3u8"] = media(10..14, extraTags = "#EXT-X-DATERANGE:ID=\"stitched-ad-14\"," +
            "CLASS=\"twitch-stitched-ad\",START-DATE=\"${isoAt(14)}\",DURATION=2.000")
        network.playlists["slow-master.m3u8"] = masterOf("slow.m3u8")
        network.playlists["slow.m3u8"] = media(10..14)
        network.delays["slow.m3u8"] = 2_500
        network.playlists["nested-master.m3u8"] = masterOf("nested.m3u8")
        network.playlists["nested.m3u8"] = network.playlists.getValue("master.m3u8")
        candidateMaster = { type ->
            when (type) {
                "popout" -> "absent.m3u8"
                "mobile_web" -> "media-master.m3u8"
                "embed" -> "offline-master.m3u8"
                "autoplay" -> "ranged-master.m3u8"
                "picture-by-picture" -> "slow-master.m3u8"
                "frontpage" -> "nested-master.m3u8"
                else -> "master.m3u8"
            }
        }
        val types = ControlledVaftPlaylist.PLAYER_TYPES.drop(1).toSet()

        val skips = awaitLog(media(10..14, ads = (10..14).toSet())) { it.firstSkips().keys.containsAll(types) }.firstSkips()

        assertEquals(mapOf("reason" to "master_io"), skips["popout"])
        assertEquals(mapOf("reason" to "master_wrong_kind"), skips["mobile_web"])
        assertEquals(mapOf("reason" to "media_io"), skips["embed"])
        assertEquals(mapOf("reason" to "ad_tail", "signal" to "live_with_range"), skips["autoplay"])
        assertEquals(mapOf("reason" to "ad_tail", "signal" to "known_marker"), skips["mobile_feed"])
        assertEquals(mapOf("reason" to "media_timeout"), skips["picture-by-picture"])
        assertEquals(mapOf("reason" to "media_wrong_kind"), skips["frontpage"])
    }

    @Test
    fun aRememberedCopyThatFailsIsLoggedWithItsFailure() {
        network.playlists["replacement.m3u8"] = media(10..14)
        publish(media(10..12))
        awaitPublication(media(10..14, ads = setOf(13, 14))) { it.segments.size == 5 }
        awaitPublication(media(10..16)) { it.segments.size == 7 }
        network.failures += "replacement.m3u8"

        awaitLog(media(10..18, ads = setOf(17, 18))) { log ->
            log.any { it.first == "candidate_skipped" && it.second["reason"] == "refresh_io" }
        }
    }

    @Test
    fun aSearchOutOfTimeLogsTheTypesStillBeingAsked() {
        network.playlists["replacement.m3u8"] = media(10..14, ads = (10..14).toSet())
        network.playlists["slower-master.m3u8"] = network.playlists.getValue("master.m3u8")
        network.delays["slower-master.m3u8"] = 5_000
        // The search's clock runs out as soon as popout's master is asked for; mobile_web's is still loading.
        network.onOpen = { name -> if (name == "master.m3u8") clockOffsetMs = 10_000 }
        candidateMaster = { type ->
            when (type) {
                "popout" -> "master.m3u8"
                "mobile_web" -> "slower-master.m3u8"
                else -> "absent.m3u8"
            }
        }

        awaitLog(media(10..14, ads = (10..14).toSet())) { log ->
            log.any { it.first == "candidate_skipped" && it.second["playerType"] == "mobile_web" && it.second["reason"] == "search_deadline" }
        }
    }

    @Test
    fun aStalledWindowAndItsResumeAreLogged() {
        publish(media(10..14))
        clockOffsetMs = 16_000 // no new segment for 16 s
        publish(media(10..14))
        publish(media(10..15))

        val log = logSoFar()
        val stalled = log.indexOfFirst { it.first == "publication_stalled" }
        assertTrue(log.toString(), stalled >= 0 && (log[stalled].second["stalledMs"] as Long) >= 15_000)
        assertTrue(log.toString(), log.drop(stalled).any { it.first == "publication_resumed" })
    }

    // The winner memory (Plan 16, spec 16.2): the source that cleaned the last break is asked first at the next.

    /** How long after the first ask from index [from] on [type] was asked; null when it was not. */
    private fun waitOf(type: String, from: Int): Long? {
        val since = asks().drop(from)
        val start = since.firstOrNull()?.atMs ?: return null
        return since.firstOrNull { it.type == type }?.let { it.atMs - start }
    }

    /** A break that only `frontpage` cleans, and its end; then a clock past every remembered route and cached master. */
    private fun aBreakCleanedByFrontpage() {
        network.playlists["front-master.m3u8"] = masterOf("front.m3u8")
        candidateMaster = { type -> if (type == "frontpage") "front-master.m3u8" else "master.m3u8" }
        publish(media(10..14))
        network.playlists["replacement.m3u8"] = media(10..17, ads = setOf(15, 16, 17))
        network.playlists["front.m3u8"] = media(10..17)
        awaitPublication(media(10..17, ads = setOf(15, 16, 17))) { it.segments.last().url.startsWith("https://cand.test/frontpage/") }
        awaitPublication(media(12..21, ads = setOf(15, 16, 17))) { it.segments.last().url == "https://primary.test/chunked/s21.ts" }
        clockOffsetMs += 61_000
    }

    @Test
    fun theLastCleanSourceIsAskedFirstAtTheNextBreak() {
        aBreakCleanedByFrontpage()
        val secondBreak = asks().size
        network.playlists["replacement.m3u8"] = media(18..25, ads = (22..25).toSet())
        network.playlists["front.m3u8"] = media(18..25)

        awaitPublication(media(18..25, ads = (22..25).toSet())) { it.segments.last().url == "https://cand.test/frontpage/s25.ts" }

        val first = waitOf("frontpage", from = 0)
        assertTrue("first break: $first ms; ${asks()}", first != null && first >= 500)
        val second = waitOf("frontpage", from = secondBreak)
        assertTrue("second break: $second ms; ${asks()}", second != null && second < 300)
        // Every other source keeps its wait.
        val since = asks().drop(secondBreak)
        assertTrue(since.toString(), since.filter { it.type in ControlledVaftPlaylist.EXTRA_PLAYER_TYPES && it.type != "frontpage" }
            .all { it.atMs - since.first().atMs >= 500 })
        assertTrue(logSoFar().toString(), logSoFar().any { it.first == "winner_asked_first" && it.second["playerType"] == "frontpage" })
    }

    @Test
    fun aFailedWinnerFallsBackToTheNormalOrder() {
        aBreakCleanedByFrontpage()
        val secondBreak = asks().size
        val loggedBefore = logSoFar().size
        // At the second break frontpage has the ad too, like every other source.
        val raw = media(18..25, ads = (22..25).toSet())
        network.playlists["replacement.m3u8"] = raw
        network.playlists["front.m3u8"] = raw

        awaitLog(raw) { log -> log.drop(loggedBefore).any { it.first == "resolved" } }

        val since = logSoFar().drop(loggedBefore)
        assertTrue(since.toString(), since.any { it.first == "winner_forgotten" && it.second["playerType"] == "frontpage" })
        val first = waitOf("frontpage", from = secondBreak)
        assertTrue("asked first: $first ms; ${asks()}", first != null && first < 300)
        // The next search asks it after its wait, as before the first break.
        clockOffsetMs += 11_000 // the cached masters expire
        val nextSearch = asks().size
        awaitLog(raw) { asks().drop(nextSearch).any { it.type == "frontpage" } }
        val next = waitOf("frontpage", from = nextSearch)
        assertTrue("next search: $next ms; ${asks()}", next != null && next >= 500)
    }
}
