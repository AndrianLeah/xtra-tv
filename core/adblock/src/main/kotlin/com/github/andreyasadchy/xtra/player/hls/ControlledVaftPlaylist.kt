package com.github.andreyasadchy.xtra.player.hls

import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.UriUtil
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.hls.playlist.HlsMediaPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.exoplayer.hls.playlist.HlsPlaylist
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLException
import kotlin.math.abs

private const val VAFT_RESOLUTION_RETRY_INITIAL_DELAY_MS = 1_000L
private const val VAFT_RESOLUTION_RETRY_MAX_DELAY_MS = 10_000L
/** How often a window that stops growing is logged again (thiscallnet's `VAFT_RESOLUTION_DIAGNOSTIC_INTERVAL_MS`). */
private const val VAFT_STALL_LOG_INTERVAL_MS = 15_000L

/** A failed request's kind, for the log: never its message or URL (thiscallnet #692's `probeFailure`). */
@UnstableApi
private fun probeFailure(error: Exception): String {
    for (cause in generateSequence<Throwable>(error) { it.cause }.take(8)) {
        when (cause) {
            is HttpDataSource.InvalidResponseCodeException -> return "http_${cause.responseCode}"
            is ParserException -> return "parse"
            is UnknownHostException -> return "dns"
            is SocketTimeoutException -> return "timeout"
            is ConnectException -> return "connect"
            is SSLException -> return "tls"
        }
    }
    return if (error is IOException) "io" else "other"
}

/**
 * Owns the sequence that the HLS loader sees, before any media is queued.
 *
 * Ported from thiscallnet/Xtra `player/hls/ControlledVaftPlaylist.kt` at 307b8db1e (see UPSTREAM.md). Same
 * algorithm and function names, except [consumeRecovery], still as at ab820b2c1 (nothing calls it); removed:
 * diagnostics, playlist capture, preferences, low-latency parts and the Xtra module. Ad markers come from
 * [TwitchVaftDetector] with the raw playlist text; other player types come from [candidates]; time comes from
 * [clock]. Why a candidate is turned down, and a stall and its end, go to [log]. Added: the player type whose copy
 * cleaned the last break is asked first, without its wait, at the next ([lastCleanType]).
 */
@UnstableApi
class ControlledVaftPlaylist(
    private val network: DataSource.Factory,
    private val candidates: CandidateMasterSource,
    private val channel: String,
    private val formats: ConcurrentHashMap<String, Format>,
    private val log: AdLog = AdLog.Logcat,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
    private val primaryType: String = "site",
    private val livePriority: Boolean = true,
    private val enabled: Boolean = true,
    /** Extra player types tried after every Twitch type (Xtra TV's playlist proxies); asked at each search. */
    private val proxyTypes: () -> List<String> = { emptyList() },
) {
    class WaitingForVerifiedMediaException : IOException("Verified live media is being resolved")
    private data class Published(
        val identity: String,
        val epochUs: Long,
        val sequence: Long,
        val discontinuity: Int,
        val sourceDiscontinuity: Int,
        val playerType: String,
        val segment: HlsMediaPlaylist.Segment,
        val format: Format? = null,
        val availableFormats: List<Format>? = null,
        val liveSequence: Long? = null,
    )

    private data class Candidate(val playerType: String, val uri: Uri, val playlist: HlsMediaPlaylist, val format: Format? = null)
    private inner class Feed(val fingerprints: ConcurrentHashMap<String, String> = ConcurrentHashMap()) {
        val published = mutableListOf<Published>()
        var candidate: Candidate? = null
        var lastSearchMs = Long.MIN_VALUE
        var resolving: Job? = null
        var lastProgressMs = clock()
        var recoveryEpochUs: Long? = null
        var recoveryAtWindowEnd = false
        var resolved: Resolution? = null
        var generation = 0L
        var qualityRefresh: Job? = null
        var lastQualityRefreshMs = Long.MIN_VALUE
        var improved: Resolution? = null
        var nextResolutionAttemptMs = Long.MIN_VALUE
        var resolutionRetryDelayMs = VAFT_RESOLUTION_RETRY_INITIAL_DELAY_MS
        var alternateLogged = false
        /** When a stall was last logged; MIN_VALUE while the window grows. */
        var lastStallLogMs = Long.MIN_VALUE
        /** The last playlist ended in ads and nothing could be published in their place. */
        @Volatile var stalled = false
        @Volatile var visible: List<Published> = emptyList()
        /** [visible]'s segments with offsets relative to its first, as [snapshot] publishes them. */
        var visibleSegments = emptyList<HlsMediaPlaylist.Segment>()
    }

    private data class Resolution(val candidate: Candidate?, val anchor: Pair<Int, Published>?, val primary: Boolean)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** One anonymous viewer for every candidate request of this playback, as thiscallnet's splicer. */
    private val deviceId = UUID.randomUUID().toString().replace("-", "")
    @Volatile private var closed = false

    fun close() {
        closed = true
        scope.cancel()
        feeds.clear()
        candidateMasters.clear()
        synchronized(warmRoutes) { warmRoutes.clear() }
        highMisses.clear()
        replacementCatalogs.clear()
        initializationClocks.clear()
        rangesByPlaylist.clear()
    }

    data class Recovery(val prioritizeLive: Boolean)

    fun consumeRecovery(windowStartUs: Long, windowEndUs: Long): Recovery? = currentFeed?.let { feed -> synchronized(feed) {
        val recovery = feed.recoveryEpochUs
        val epochUs = if (feed.recoveryAtWindowEnd) windowEndUs else windowStartUs
        if (recovery != null && epochUs >= recovery) {
            feed.recoveryEpochUs = null
            Recovery(feed.recoveryAtWindowEnd)
        } else null
    } }

    private val subtitleRoutes = ConcurrentHashMap.newKeySet<String>()
    private val feeds = ConcurrentHashMap<String, Feed>()
    private data class CachedMaster(val playlist: HlsMultivariantPlaylist, val fetchedMs: Long)
    private val candidateMasters = ConcurrentHashMap<String, CachedMaster>()
    // Keep only route metadata. Every reuse must fetch and verify a fresh media window.
    private data class WarmRoute(val type: String, val uri: Uri, val format: Format, val verifiedMs: Long)
    private val warmRoutes = linkedMapOf<String, WarmRoute>()
    private val highMisses = ConcurrentHashMap<String, Long>()

    /**
     * The player type whose copy cleaned the last break of this playback, asked first at the next (an idea of
     * XtraPlus, see UPSTREAM.md); only the search that opens a break reads and sets it ([findCandidate]).
     */
    private val lastCleanType = AtomicReference<String?>(null)

    private fun highRenditionCoolingDown(type: String): Boolean =
        highMisses[type]?.let { clock() - it < 10_000L } == true

    private fun remember(candidate: Candidate) {
        val format = candidate.format ?: return
        synchronized(warmRoutes) {
            if (closed) return
            warmRoutes.remove(candidate.playerType)
            warmRoutes[candidate.playerType] = WarmRoute(candidate.playerType, candidate.uri, format, clock())
            if (warmRoutes.size > 3) warmRoutes.remove(warmRoutes.keys.first())
        }
    }
    private val replacementCatalogs = ConcurrentHashMap<String, List<Format>>()
    private val initializationClocks = ConcurrentHashMap<String, Map<Long, FragmentedMp4Clock.Track>>()
    /** Ad date ranges read from each parsed playlist's raw text (Media3 drops Twitch's ad ranges). */
    private val rangesByPlaylist: MutableMap<HlsMediaPlaylist, List<TwitchVaftDetector.AdRange>> =
        Collections.synchronizedMap(WeakHashMap())
    @Volatile private var currentFeed: Feed? = null
    @Volatile private var alternateQualityLimit: Pair<Int, Float?>? = null

    fun setAlternateQualityLimit(height: Int?, frameRate: Float?) {
        val next = height?.takeIf { it > 0 }?.let { it to frameRate }
        if (next == alternateQualityLimit) return
        alternateQualityLimit = next
        feeds.values.forEach { feed -> synchronized(feed) {
            feed.generation++
            feed.resolving?.cancel()
            feed.qualityRefresh?.cancel()
            feed.resolved = null
            feed.improved = null
            feed.candidate = null
            feed.lastSearchMs = Long.MIN_VALUE
            feed.lastQualityRefreshMs = Long.MIN_VALUE
            feed.nextResolutionAttemptMs = Long.MIN_VALUE
            feed.resolutionRetryDelayMs = VAFT_RESOLUTION_RETRY_INITIAL_DELAY_MS
        } }
    }

    fun selectFormat(format: Format?) {
        if (format == null) return
        val sameKind = feeds.entries.filter { (formats[it.key]?.height?.let { height -> height > 0 }) == (format.height > 0) }
        val matching = sameKind.filter { formats[it.key]?.let { value ->
            value.height == format.height && value.frameRate == format.frameRate &&
                Util.getCodecsOfType(value.codecs, if (format.height > 0) C.TRACK_TYPE_VIDEO else C.TRACK_TYPE_AUDIO) ==
                Util.getCodecsOfType(format.codecs, if (format.height > 0) C.TRACK_TYPE_VIDEO else C.TRACK_TYPE_AUDIO)
        } == true }
        // The extractor can report replacement dimensions and codec level under the original manifest ID.
        val exact = sameKind.firstOrNull { formats[it.key] == format }
            ?: sameKind.singleOrNull { format.id != null && formats[it.key]?.id == format.id }
            ?: matching.singleOrNull()
        exact?.value?.let { currentFeed = it }
    }

    fun availableFormatsAt(epochUs: Long): List<Format>? {
        val item = currentFeed?.visible?.lastOrNull {
            epochUs >= it.epochUs && epochUs < it.epochUs + it.segment.durationUs
        } ?: return null
        if (item.playerType == primaryType) return null
        // Catalog probes can finish while this segment is already queued.
        return (replacementCatalogs[item.playerType] ?: item.availableFormats)?.let { catalog ->
            (catalog + listOfNotNull(item.format)).distinctBy { Triple(it.height, it.frameRate, it.codecs) }
        }
    }

    fun formatAt(epochUs: Long): Format? = currentFeed?.visible?.lastOrNull {
        epochUs >= it.epochUs && epochUs < it.epochUs + it.segment.durationUs
    }?.takeIf { it.playerType != primaryType }?.format

    fun isAlternateAt(epochUs: Long): Boolean = currentFeed?.visible?.any {
        it.playerType != primaryType && epochUs >= it.epochUs && epochUs < it.epochUs + it.segment.durationUs
    } == true

    fun playerTypeAt(epochUs: Long): String? = currentFeed?.visible?.lastOrNull {
        epochUs >= it.epochUs && epochUs < it.epochUs + it.segment.durationUs
    }?.playerType

    fun nextChangeAfter(epochUs: Long): Long? {
        val visible = currentFeed?.visible ?: return null
        for (index in 1 until visible.size) {
            val a = visible[index - 1]
            val b = visible[index]
            if (b.epochUs > epochUs &&
                ((a.playerType != primaryType) != (b.playerType != primaryType) || a.format != b.format)
            ) return b.epochUs
        }
        return null
    }

    /** Whether nothing has been published yet because every source still shows an ad. */
    fun isWaiting(): Boolean = currentFeed?.let { synchronized(it) { it.published.isEmpty() } } ?: false

    /** Whether the last playlist only added ads and no source had a clean copy: what is buffered still plays, then nothing does. */
    fun isStalled(): Boolean = currentFeed?.stalled ?: false

    fun transform(uri: Uri, playlist: HlsPlaylist, raw: String): HlsPlaylist {
        if (playlist is HlsMultivariantPlaylist) {
            playlist.variants.forEach { formats[route(it.url)] = it.format }
            playlist.audios.forEach { rendition -> rendition.url?.let { formats[route(it)] = rendition.format } }
            playlist.subtitles.forEach { rendition -> rendition.url?.let { subtitleRoutes += route(it) } }
            return playlist
        }
        if (playlist !is HlsMediaPlaylist) return playlist
        if (route(uri) in subtitleRoutes) return playlist
        val ranges = TwitchVaftDetector.dateRanges(raw)
        rangesByPlaylist[playlist] = ranges
        val format = formats[route(uri)] ?: throw IOException("Controlled live rendition is missing its format")
        val feed = feeds.getOrPut(route(uri)) { Feed() }
        return synchronized(feed) {
            if (currentFeed == null && format.height > 0) currentFeed = feed
            val blocked = if (enabled) marked(playlist, ranges) else Collections.nCopies(playlist.segments.size, false)
            val tailBlocked = blocked.lastOrNull() == true
            if (tailBlocked) log.event("blocked_tail", mapOf("channel" to channel, "withheld" to blocked.count { it }))
            val before = feed.published.lastOrNull()?.sequence
            val resolved = feed.resolved.also { feed.resolved = null }
            val blockedAhead = if (resolved?.primary == true) {
                // Revalidate against this response, rather than publishing an older primary response.
                val anchorIdentity = resolved.anchor?.second?.identity
                val source = resolved.candidate?.playlist
                val anchorIndex = resolved.anchor?.first
                val sourceIdentity = if (source != null && anchorIndex != null) identity(source, source.segments[anchorIndex]) else null
                val anchor = if (sourceIdentity != null) playlist.segments.indexOfFirst {
                    identity(playlist, it) == sourceIdentity
                }.takeIf { it >= 0 }?.let { index ->
                    feed.published.lastOrNull { it.identity == anchorIdentity }?.let { index to it }
                } else null
                append(feed, playlist, primaryType, blocked, anchor, format)
            } else append(feed, playlist, primaryType, blocked, format = format)
            val primaryExtended = feed.published.lastOrNull()?.let { it.sequence != before && it.playerType == primaryType } == true
            if (primaryExtended && !tailBlocked) {
                feed.candidate = null
                feed.qualityRefresh?.cancel()
                feed.improved = null
            }
            val improved = feed.improved.also { feed.improved = null }
            var improvedApplied = false
            if (!primaryExtended && improved != null) {
                improved.candidate?.let { candidate ->
                    val previous = feed.published.lastOrNull()?.sequence
                    append(feed, candidate.playlist, candidate.playerType, marked(candidate.playlist), improved.anchor, candidate.format)
                    if (feed.published.lastOrNull()?.sequence != previous) {
                        feed.candidate = candidate
                        improvedApplied = true
                        feed.generation++
                        feed.resolving?.cancel()
                        feed.resolved = null
                        feed.nextResolutionAttemptMs = Long.MIN_VALUE
                        feed.resolutionRetryDelayMs = VAFT_RESOLUTION_RETRY_INITIAL_DELAY_MS
                    }
                }
            }
            if (resolved != null && !resolved.primary && !primaryExtended && !improvedApplied && feed.candidate == null) {
                feed.candidate = resolved.candidate
                resolved.candidate?.let {
                    val candidateBlocked = marked(it.playlist)
                    append(feed, it.playlist, it.playerType, candidateBlocked, resolved.anchor, it.format)
                    recoverExpiredWindow(feed, it.playlist, candidateBlocked, clock(), it.playerType, it.format)
                    if (feed.published.lastOrNull()?.playerType == it.playerType) feed.candidate = it
                }
            }
            val now = clock()
            if (feed.published.lastOrNull()?.sequence != before) feed.lastProgressMs = now
            recoverExpiredWindow(feed, playlist, blocked, now, format = format)
            // append inspects the same aligned timeline used for publication.
            val last = feed.published.lastOrNull()
            feed.stalled = tailBlocked && last?.sequence == before
            val needsResolution = tailBlocked || blockedAhead ||
                (!primaryExtended && feed.candidate != null) || (last != null && last.playerType != primaryType)
            if (!needsResolution && primaryExtended) {
                feed.generation++
                feed.resolving?.cancel()
                feed.resolved = null
                feed.nextResolutionAttemptMs = Long.MIN_VALUE
                feed.resolutionRetryDelayMs = VAFT_RESOLUTION_RETRY_INITIAL_DELAY_MS
            }
            if (feed.published.isEmpty()) {
                if (needsResolution) resolveAsync(feed, format, uri, playlist, blocked, now)
                log.event("waiting", mapOf("channel" to channel, "withheld" to blocked.count { it }))
                // Keep this source alive while an ad window or an empty live edge is
                // being resolved. Turning the wait into a terminal IOException makes
                // the player restart the source and can repeatedly reset VAFT state.
                throw WaitingForVerifiedMediaException()
            }
            // A window that stops growing is logged, at most every 15 s, and so is its resume (thiscallnet #692).
            val stalledMs = now - feed.lastProgressMs
            val wasStalled = feed.lastStallLogMs != Long.MIN_VALUE
            val resumed = wasStalled && feed.published.last().sequence != before
            if (resumed || (stalledMs >= VAFT_STALL_LOG_INTERVAL_MS &&
                    (!wasStalled || now - feed.lastStallLogMs >= VAFT_STALL_LOG_INTERVAL_MS))) {
                feed.lastStallLogMs = if (resumed) Long.MIN_VALUE else now
                log.event(
                    if (resumed) "publication_resumed" else "publication_stalled",
                    if (resumed) mapOf("channel" to channel) else mapOf("channel" to channel, "stalledMs" to stalledMs),
                )
            }
            while (feed.published.size > 30) feed.published.removeAt(0)
            if (feed.fingerprints.size > 120) feed.fingerprints.clear()
            val publishedLast = feed.published.last()
            // Published segments never change: the window and its relative offsets change only with its tail.
            if (feed.visible.lastOrNull() !== publishedLast) {
                val first = feed.published.first()
                feed.visible = feed.published.toList()
                feed.visibleSegments = feed.visible.map {
                    it.segment.copyWith(it.epochUs - first.epochUs, it.discontinuity - first.discontinuity)
                }
            }
            val result = snapshot(playlist, feed)
            if (needsResolution) resolveAsync(feed, format, uri, playlist, blocked, now)
            if (publishedLast.playerType != primaryType) refreshAlternateQuality(feed, format, now)
            val alternate = publishedLast.playerType != primaryType
            if (alternate != feed.alternateLogged) {
                feed.alternateLogged = alternate
                log.event(if (alternate) "alternate_active" else "primary_restored", mapOf(
                    "channel" to channel, "playerType" to publishedLast.playerType, "height" to publishedLast.format?.height,
                ))
            }
            log.event("publish", mapOf(
                "channel" to channel, "height" to format.height, "count" to feed.published.size,
                "alternate" to alternate, "withheld" to blocked.count { it },
            ))
            result
        }
    }

    private fun resolveAsync(feed: Feed, format: Format, uri: Uri, primary: HlsMediaPlaylist, blocked: List<Boolean>, now: Long) {
        if (closed || feed.resolving?.isActive == true ||
            (feed.nextResolutionAttemptMs != Long.MIN_VALUE && now < feed.nextResolutionAttemptMs) ||
            (feed.lastSearchMs != Long.MIN_VALUE && now - feed.lastSearchMs < 500L)) return
        feed.lastSearchMs = now
        val probe = Feed(feed.fingerprints).also {
            it.published.addAll(feed.published)
            it.lastProgressMs = feed.lastProgressMs
        }
        val wanted = wantedFormat(format)
        val known = feed.candidate?.takeIf { it.format == null || (compatible(it.format, wanted) && it.format.height <= wanted.height) }
        val generation = feed.generation
        // Retain committed segments, but never publish cached prefetch while its refresh is pending.
        feed.candidate = null
        feed.resolving = scope.launch {
            val result = withTimeoutOrNull(8_000L) {
                val primaryAnchor = contentAnchor(probe, primary, blocked)
                val before = probe.published.lastOrNull()?.sequence
                append(probe, primary, primaryType, blocked, primaryAnchor, format)
                if (probe.published.lastOrNull()?.sequence != before) {
                    Resolution(Candidate(primaryType, uri, primary), primaryAnchor, true)
                } else {
                    resolveReplacement(wanted, probe, known) ?: Resolution(null, null, false)
                }
            }
            val completedAtMs = clock()
            synchronized(feed) {
                if (closed || generation != feed.generation) return@launch
                feed.resolved = result ?: Resolution(null, null, false)
                if (result?.candidate == null) {
                    val retryDelayMs = feed.resolutionRetryDelayMs
                    feed.nextResolutionAttemptMs = completedAtMs + retryDelayMs
                    feed.resolutionRetryDelayMs = (retryDelayMs * 2L).coerceAtMost(VAFT_RESOLUTION_RETRY_MAX_DELAY_MS)
                } else {
                    feed.nextResolutionAttemptMs = Long.MIN_VALUE
                    feed.resolutionRetryDelayMs = VAFT_RESOLUTION_RETRY_INITIAL_DELAY_MS
                }
            }
            log.event("resolved", mapOf(
                "channel" to channel,
                "outcome" to when {
                    result == null -> "timed_out"
                    result.candidate == null -> "no_media"
                    result.primary -> "primary_media"
                    else -> "replacement_media"
                },
                "playerType" to result?.candidate?.playerType,
            ))
        }
    }

    private fun wantedFormat(format: Format): Format {
        val limit = alternateQualityLimit ?: return format
        // The selected primary track can still be at the previous, lower rung while
        // a manual quality change is taking effect. Keep the user's requested target
        // independent of that transient track selection so VAFT can probe upward.
        return if (format.height > 0) {
            format.buildUpon().setHeight(limit.first).setFrameRate(limit.second ?: format.frameRate).build()
        } else format
    }

    /** A fast healthy fallback must not cancel the search for a better rendition. */
    private fun refreshAlternateQuality(feed: Feed, format: Format, now: Long) {
        if (closed || feed.qualityRefresh?.isActive == true ||
            (feed.lastQualityRefreshMs != Long.MIN_VALUE && now - feed.lastQualityRefreshMs < 5_000L)) return
        val current = feed.published.lastOrNull() ?: return
        val currentFormat = current.format ?: return
        val wanted = wantedFormat(format)
        val generation = feed.generation
        val probe = Feed(feed.fingerprints).also {
            it.published.addAll(feed.published)
            it.lastProgressMs = feed.lastProgressMs
        }
        feed.lastQualityRefreshMs = now
        feed.qualityRefresh = scope.launch {
            withTimeoutOrNull(8_000L) {
                val belowTarget = currentFormat.height < wanted.height ||
                    (currentFormat.height == wanted.height && currentFormat.frameRate < wanted.frameRate)
                // Playback recovery takes priority over populating the menu. Save a
                // usable result before slower catalog inspection can exhaust this job.
                val result = if (belowTarget) {
                    findCandidate(wanted, probe, currentFormat)?.let { usableReplacement(probe, it) }
                } else null
                synchronized(feed) {
                    if (!closed && generation == feed.generation) feed.improved = result
                }
                val master = candidateMaster(current.playerType)
                if (master != null) {
                    // Only offer renditions whose current media playlist was inspected.
                    val inspected = coroutineScope {
                        master.variants.filter { compatible(it.format, format) }.map { variant -> async {
                            if (variant.format.height >= 1440 && highRenditionCoolingDown(current.playerType)) {
                                return@async variant.format to null
                            }
                            val playable = try {
                                withTimeoutOrNull(1_500L) { fetch(variant.url) as? HlsMediaPlaylist }
                                    ?.let { it.segments.isNotEmpty() && marked(it).lastOrNull() == false }
                            } catch (error: CancellationException) { throw error } catch (_: IOException) { null }
                            variant.format to playable
                        } }.awaitAll()
                    }
                    val previous = replacementCatalogs[current.playerType].orEmpty()
                    replacementCatalogs[current.playerType] = inspected.mapNotNull { (format, playable) ->
                        format.takeIf { playable == true || (playable == null && format in previous) }
                    }.distinct()
                }
            }
        }
    }

    private fun compatible(candidate: Format, wanted: Format): Boolean {
        if ((candidate.height > 0) != (wanted.height > 0)) return false
        if (candidate.height <= 0) return candidate.codecs?.substringBefore('.') == wanted.codecs?.substringBefore('.')
        val requested = MimeTypes.getVideoMediaMimeType(wanted.codecs)
        val offered = MimeTypes.getVideoMediaMimeType(candidate.codecs)
        // Media3 recognizes both HEVC sample entries and audio-first codec lists.
        // Never infer compatibility between two different unknown codec strings.
        return if (requested != null) requested == offered else candidate.codecs == wanted.codecs
    }

    /** [type]'s master, fresh or else the cached one; why a fresh one could not be had goes to [failed] (#692). */
    private suspend fun candidateMaster(type: String, failed: (String) -> Unit = {}): HlsMultivariantPlaylist? {
        val cached = candidateMasters[type]
        val now = clock()
        if (cached != null && now - cached.fetchedMs < 10_000L) return cached.playlist
        return try {
            val url = candidates.masterUrl(channel, type, deviceId) ?: return cached?.playlist
            (fetch(Uri.parse(url)) as? HlsMultivariantPlaylist)?.also {
                candidateMasters[type] = CachedMaster(it, now)
            } ?: run {
                failed("master_wrong_kind")
                cached?.playlist
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            failed("master_${probeFailure(error)}")
            cached?.playlist
        }
    }

    private suspend fun resolveReplacement(format: Format, feed: Feed, known: Candidate?): Resolution? = coroutineScope {
        val results = Channel<Resolution?>(Channel.UNLIMITED)
        val jobs = mutableListOf<Job>()
        val now = clock()
        val routes = synchronized(warmRoutes) {
            warmRoutes.values.filter {
                now - it.verifiedMs < 60_000L && it.uri != known?.uri &&
                    compatible(it.format, format) && it.format.height <= format.height
            }.sortedByDescending { it.format.height }.distinctBy { it.uri }
        }
        // A search opens a break when no copy is in use: none known, and the window ends on the primary or is empty.
        val opensBreak = known == null && feed.published.lastOrNull()?.playerType.let { it == null || it == primaryType }
        fun refresh(type: String, uri: Uri, rendition: Format?, cached: WarmRoute?) = launch {
            if (known != null && cached != null) delay(100L)
            val result = withTimeoutOrNull(2_000L) {
                try {
                    (fetch(uri) as? HlsMediaPlaylist)?.let {
                        usableReplacement(feed, Candidate(type, uri, it, rendition), allowCurrentTail = cached == null)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: IOException) {
                    logSkipped(type, "refresh_${probeFailure(error)}")
                    null
                }
            }
            if (result == null) synchronized(warmRoutes) {
                val entry = warmRoutes[type]
                if (entry?.uri == uri && entry.verifiedMs <= now) warmRoutes.remove(type)
            }
            results.trySend(result)
        }
        if (known != null) jobs += refresh(known.playerType, known.uri, known.format, null)
        for (route in routes) jobs += refresh(route.type, route.uri, route.format, route)
        jobs += launch {
            // A healthy cached route gets a short head start. A slow or stale route
            // must not hold up the other player types for its whole timeout.
            if (known != null || routes.isNotEmpty()) delay(150L)
            results.send(findCandidate(format, feed, opensBreak = opensBreak)?.let { usableReplacement(feed, it) })
        }
        try {
            repeat(jobs.size) {
                results.receive()?.let { result ->
                    result.candidate?.let(::remember)
                    return@coroutineScope result
                }
            }
            null
        } finally {
            jobs.forEach { it.cancel() }
            results.close()
        }
    }

    private suspend fun usableReplacement(feed: Feed, candidate: Candidate, allowCurrentTail: Boolean = false): Resolution? {
        val blocked = marked(candidate.playlist)
        if (blocked.lastOrNull() != false) return null
        val anchor = contentAnchor(feed, candidate.playlist, blocked)
        val probe = Feed(feed.fingerprints).also {
            it.published.addAll(feed.published)
            it.lastProgressMs = feed.lastProgressMs
        }
        val before = probe.published.lastOrNull()?.sequence
        append(probe, candidate.playlist, candidate.playerType, blocked, anchor, candidate.format)
        recoverExpiredWindow(probe, candidate.playlist, blocked, clock(), candidate.playerType, candidate.format)
        val currentTail = feed.published.lastOrNull()
        // A fresh response may still end at the current tail while the next segment
        // is being produced. Keep that healthy route.
        val refreshedTail = allowCurrentTail && currentTail != null && currentTail.playerType == candidate.playerType &&
            candidate.playlist.segments.lastOrNull()?.let { identity(candidate.playlist, it) } == currentTail.identity
        return if (probe.published.lastOrNull()?.sequence != before || refreshedTail) Resolution(candidate, anchor, false) else null
    }

    private fun recoverExpiredWindow(feed: Feed, raw: HlsMediaPlaylist, blocked: List<Boolean>, now: Long,
                                     type: String = primaryType, format: Format? = null) {
        val previous = feed.published.lastOrNull() ?: return
        if (!raw.hasProgramDateTime) return
        val first = raw.segments.firstOrNull() ?: return
        val index = maxOf(blocked.indexOfLast { it } + 1, raw.segments.size - 3)
        if (index >= raw.segments.size) return
        val prioritizeLive = enabled && livePriority
        val previousEndUs = previous.epochUs + previous.segment.durationUs
        if (prioritizeLive) {
            // Only jump to a verified clean suffix which is meaningfully newer.
            // Comparing the source clock also catches delay retained by content alignment.
            if (raw.startTimeUs + raw.segments[index].relativeStartTimeUs < previousEndUs + 6_000_000L) return
        } else {
            if (now - feed.lastProgressMs < 8_000L ||
                raw.startTimeUs + first.relativeStartTimeUs <= previousEndUs + 2_000L) return
        }
        val replacement = Feed(feed.fingerprints)
        append(replacement, raw, type, blocked, format = format)
        val fresh = replacement.published.dropWhile { it.epochUs < raw.startTimeUs + raw.segments[index].relativeStartTimeUs }
        if (fresh.isEmpty()) return
        // Keep the old sequence available until the player receives the new timeline
        // and seeks. Evicting it here races the loader into BEHIND_LIVE_WINDOW.
        if (!prioritizeLive) feed.published.clear()
        feed.generation++
        feed.resolving?.cancel()
        feed.candidate = null
        feed.resolved = null
        feed.nextResolutionAttemptMs = Long.MIN_VALUE
        feed.resolutionRetryDelayMs = VAFT_RESOLUTION_RETRY_INITIAL_DELAY_MS
        feed.published.addAll(fresh.mapIndexed { offset, item -> item.copy(
            sequence = previous.sequence + offset + 1, discontinuity = previous.discontinuity + 1,
        ) })
        feed.recoveryEpochUs = fresh.first().epochUs
        feed.recoveryAtWindowEnd = prioritizeLive
        feed.lastProgressMs = now
        log.event(if (prioritizeLive) "live_priority_recovery" else "expired_window_recovery", mapOf("channel" to channel))
    }

    private fun route(uri: Uri): String = uri.buildUpon().clearQuery().build().toString()

    /** Why [type] gave no candidate (#692); [signal] says which marker, when the reason is an ad tail. */
    private fun logSkipped(type: String, reason: String, signal: String? = null) = log.event("candidate_skipped", buildMap {
        put("channel", channel)
        put("playerType", type)
        put("reason", reason)
        if (signal != null) put("signal", signal)
    })

    private fun rangesOf(playlist: HlsMediaPlaylist): List<TwitchVaftDetector.AdRange> = rangesByPlaylist[playlist].orEmpty()

    /** The primary passes the ranges it has just read (#703); a fetched playlist's were recorded by [fetch]. */
    private fun marked(playlist: HlsMediaPlaylist, ranges: List<TwitchVaftDetector.AdRange> = rangesOf(playlist)): List<Boolean> =
        TwitchVaftDetector.marked(playlist, ranges)

    /** Which marker made [playlist]'s last segment an ad: its title's category, and whether a date range covers it (#692). */
    private fun tailSignal(playlist: HlsMediaPlaylist): String {
        val tail = playlist.segments.last()
        val title = TwitchVaftDetector.titleEvidence(tail.title)
        return if (TwitchVaftDetector.inDateRange(playlist, tail, rangesOf(playlist))) "${title}_with_range" else title
    }

    private fun identity(playlist: HlsMediaPlaylist, segment: HlsMediaPlaylist.Segment): String {
        val path = UriUtil.resolveToUri(playlist.baseUri, segment.url).path
        return "$path:${segment.byteRangeOffset}:${segment.byteRangeLength}:${segment.durationUs}"
    }

    private fun append(feed: Feed, playlist: HlsMediaPlaylist, type: String, blocked: List<Boolean>,
                       contentAnchor: Pair<Int, Published>? = null, format: Format? = null): Boolean {
        val input = playlist.segments
        if (input.isEmpty()) return false
        // A reload without a new segment ends on the published tail: match it before indexing the window (#703).
        if (contentAnchor == null && feed.published.lastOrNull()?.identity == identity(playlist, input.last())) return false
        val liveBase = liveSequenceBase(playlist)
        val known = feed.published.associateByTo(HashMap()) { it.identity }
        var overlap = contentAnchor?.second
        val overlapIndex = contentAnchor?.first ?: if (known.isEmpty()) -1 else input.indexOfLast {
            overlap = known[identity(playlist, it)]
            overlap != null
        }
        var firstIndex = if (overlap != null) overlapIndex + 1 else 0
        if (feed.published.isEmpty()) firstIndex = blocked.indexOfLast { it } + 1
        val origin = overlap?.let { it.epochUs - input[overlapIndex].relativeStartTimeUs }
            ?: playlist.startTimeUs
        for (index in firstIndex until input.size) {
            val segment = input[index]
            val key = identity(playlist, segment)
            if (key in known) continue
            val previous = feed.published.lastOrNull()
            val proposed = origin + segment.relativeStartTimeUs
            val nextEpoch = previous?.let { it.epochUs + it.segment.durationUs } ?: proposed
            if (blocked[index] && (previous == null || proposed + segment.durationUs > nextEpoch + 2_000L)) return true
            if (previous != null && abs(proposed - nextEpoch) > 2_000L) {
                if (proposed < nextEpoch) continue
                break
            }
            val sourceDiscontinuity = playlist.discontinuitySequence + segment.relativeDiscontinuitySequence
            val discontinuity = (previous?.discontinuity ?: 0) + if (previous != null &&
                ((previous.playerType == type && previous.sourceDiscontinuity != sourceDiscontinuity) ||
                    (previous.playerType != type && overlap == null) ||
                    (previous.format != null && format != null &&
                        (previous.format.height != format.height || previous.format.frameRate != format.frameRate ||
                            previous.format.codecs != format.codecs)))) 1 else 0
            val published = Published(key, nextEpoch, previous?.sequence?.plus(1) ?: playlist.mediaSequence + index,
                discontinuity, sourceDiscontinuity, type, absolute(playlist.baseUri, segment), format,
                if (type != primaryType) replacementCatalogs[type] else null, liveBase?.plus(index))
            feed.published += published
            known[key] = published
        }
        return false
    }

    // Twitch emits one base for the window. Do not extrapolate across an
    // inserted ad, delta update or discontinuity where numbering can diverge.
    private fun liveSequenceBase(playlist: HlsMediaPlaylist): Long? {
        if (!playlist.hasProgramDateTime || playlist.tags.any { it.startsWith("#EXT-X-SKIP:") }) return null
        val tag = playlist.tags.singleOrNull { it.startsWith("#EXT-X-TWITCH-LIVE-SEQUENCE:") } ?: return null
        return tag.substringAfter(':').trim().toLongOrNull()?.takeIf {
            it >= 0 && it == playlist.mediaSequence && playlist.segments.all { segment -> segment.relativeDiscontinuitySequence == 0 }
        }
    }

    /** Signed paths can differ for the same transport bytes. Only inspect a switch boundary. */
    private suspend fun contentAnchor(feed: Feed, playlist: HlsMediaPlaylist, blocked: List<Boolean>): Pair<Int, Published>? {
        if (feed.published.isEmpty()) return null
        val known = feed.published.mapTo(HashSet()) { it.identity }
        if (playlist.segments.any { identity(playlist, it) in known }) return null
        val inputs = playlist.segments.indices.filter { !blocked[it] }.takeLast(3)
        if (inputs.isEmpty()) return null
        val outputs = feed.published.takeLast(3)
        val base = liveSequenceBase(playlist)
        if (base != null) {
            for (index in inputs.asReversed()) {
                val segment = playlist.segments[index]
                if (segment.hasGapTag) continue
                val epoch = playlist.startTimeUs + segment.relativeStartTimeUs
                val match = outputs.lastOrNull {
                    !it.segment.hasGapTag && it.liveSequence == base + index && it.segment.durationUs == segment.durationUs &&
                        abs(it.epochUs - epoch) <= 2_000L
                }
                if (match != null) return index to match
            }
        }
        return withTimeoutOrNull(1_500L) {
            coroutineScope {
                val incoming = inputs.map { index -> async {
                    index to fingerprint(feed, absolute(playlist.baseUri, playlist.segments[index]))
                } }
                val previous = outputs.map { item -> async { item to fingerprint(feed, item.segment) } }
                val incomingValues = incoming.awaitAll()
                val previousValues = previous.awaitAll()
                incomingValues.asReversed().firstNotNullOfOrNull { (index, digest) ->
                    digest?.let { value -> previousValues.lastOrNull { (item, known) ->
                        known == value && item.segment.durationUs == playlist.segments[index].durationUs
                    }?.first?.let { index to it } }
                }
            }
        }
    }

    private suspend fun fingerprint(feed: Feed, segment: HlsMediaPlaylist.Segment): String? {
        if (segment.hasGapTag || segment.fullSegmentEncryptionKeyUri != null) return null
        val key = "${segment.url}:${segment.byteRangeOffset}:${segment.byteRangeLength}"
        feed.fingerprints[key]?.let { return it }
        return try {
            runInterruptible(Dispatchers.IO) {
                val source = network.createDataSource()
                try {
                    val limit = minOf(65_536L, segment.byteRangeLength.takeIf { it > 0 } ?: 65_536L)
                    source.open(DataSpec.Builder().setUri(segment.url).setPosition(segment.byteRangeOffset).setLength(limit).build())
                    val bytes = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var remaining = limit
                    var count = 0L
                    while (remaining > 0 && !Thread.currentThread().isInterrupted) {
                        val size = source.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        if (size == C.RESULT_END_OF_INPUT) break
                        bytes.write(buffer, 0, size)
                        remaining -= size
                        count += size
                    }
                    if (count < 188L) null else {
                        val prefix = bytes.toByteArray()
                        val clocks = segment.initializationSegment?.let { init ->
                            val initKey = "${init.url}:${init.byteRangeOffset}:${init.byteRangeLength}"
                            if (initializationClocks.size > 120) initializationClocks.clear()
                            initializationClocks[initKey] ?: readInitializationClocks(init).also { initializationClocks[initKey] = it }
                        }.orEmpty()
                        FragmentedMp4Clock.signature(prefix, clocks) ?: TransportStreamClock.signature(prefix) ?: "$count:" + MessageDigest.getInstance("SHA-256")
                            .digest(prefix).joinToString("") { "%02x".format(it) }
                    }
                } finally { val _ = runCatching { source.close() } }
            }?.also { feed.fingerprints[key] = it }
        } catch (error: CancellationException) { throw error } catch (_: IOException) { null }
    }

    private fun readInitializationClocks(segment: HlsMediaPlaylist.Segment): Map<Long, FragmentedMp4Clock.Track> {
        val source = network.createDataSource()
        return try {
            source.open(DataSpec.Builder().setUri(segment.url).setPosition(segment.byteRangeOffset)
                .setLength(segment.byteRangeLength.takeIf { it > 0 } ?: C.LENGTH_UNSET.toLong()).build())
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(4 * 1024)
            while (bytes.size() < 65_536) {
                val size = source.read(buffer, 0, minOf(buffer.size, 65_536 - bytes.size()))
                if (size == C.RESULT_END_OF_INPUT) break
                bytes.write(buffer, 0, size)
            }
            FragmentedMp4Clock.tracks(bytes.toByteArray())
        } finally { val _ = runCatching { source.close() } }
    }

    private fun absolute(base: String, segment: HlsMediaPlaylist.Segment): HlsMediaPlaylist.Segment =
        HlsMediaPlaylist.Segment(
            UriUtil.resolve(base, segment.url), segment.initializationSegment?.let { absolute(base, it) },
            segment.title, segment.durationUs, segment.relativeDiscontinuitySequence, segment.relativeStartTimeUs,
            segment.drmInitData, segment.fullSegmentEncryptionKeyUri?.let { UriUtil.resolve(base, it) },
            segment.encryptionIV, segment.byteRangeOffset, segment.byteRangeLength, segment.hasGapTag, emptyList(),
        )

    /** Low latency is off in Xtra TV: no trailing parts are published (thiscallnet publishes verified parts). */
    private fun snapshot(raw: HlsMediaPlaylist, feed: Feed): HlsMediaPlaylist {
        val published = feed.visible
        val first = published.first()
        return HlsMediaPlaylist(
            raw.playlistType, raw.baseUri, raw.tags, C.TIME_UNSET, false, first.epochUs,
            true, first.discontinuity, first.sequence, raw.version,
            ((published.maxOf { it.segment.durationUs } + 999_999L) / 1_000_000L) * 1_000_000L,
            C.TIME_UNSET,
            raw.hasIndependentSegments,
            raw.hasEndTag && published.last().identity == raw.segments.lastOrNull()?.let { identity(raw, it) },
            raw.hasProgramDateTime, raw.protectionSchemes,
            feed.visibleSegments,
            emptyList(), HlsMediaPlaylist.ServerControl(C.TIME_UNSET, false, C.TIME_UNSET, C.TIME_UNSET, false),
            emptyMap(), emptyList(), raw.lastSeenInitSegment,
        )
    }

    /**
     * A clean copy from another player type, or null. Only a search that [opensBreak] uses [lastCleanType]: it asks
     * that type without its wait, and once it has ended, not cancelled, remembers in its place the type of the copy it
     * chose if that type has a wait and the copy is at the [wanted] rendition, and else none.
     */
    private suspend fun findCandidate(wanted: Format, feed: Feed, betterThan: Format? = null, opensBreak: Boolean = false): Candidate? {
        val deadline = clock() + 7_000L
        val proxies = proxyTypes()
        val types = PLAYER_TYPES.filter { it != primaryType } + proxies
        val first = lastCleanType.get()?.takeIf { opensBreak && it in types }
        if (first != null) log.event("winner_asked_first", mapOf("channel" to channel, "playerType" to first))
        fun Format.isWanted() = height == wanted.height && (wanted.frameRate <= 0 || frameRate >= wanted.frameRate)
        fun waitMs(type: String) = when (type) {
            // Backups for when Twitch puts the break on every main type; later, so the
            // healthy path does not double its token traffic (thiscallnet #673).
            in EXTRA_PLAYER_TYPES -> 600L
            // Proxies last: Twitch's own backups answer first (about 1.3 s on the Shield).
            in proxies -> PROXY_DELAY_MS
            else -> 0L
        }
        val found = coroutineScope {
            val results = Channel<Candidate?>(Channel.UNLIMITED)
            val finished = ConcurrentHashMap.newKeySet<String>()
            val jobs = types.map { type -> launch {
                // Why this player type gave no candidate: logged, since ad behaviour on Twitch changes often.
                var skipped = "no_master"
                // Which marker made the tail an ad, when that is why (#692).
                var signal: String? = null
                val candidate = try {
                    // The last clean source loses its own wait; the others keep theirs.
                    if (type != first) delay(waitMs(type))
                    val master = candidateMaster(type) { failure -> skipped = failure }
                    // Skip repeat upgrade probes, but keep the high rung as a
                    // last resort if every lower rendition fails during recovery.
                    val preferLower = wanted.height >= 1440 && highRenditionCoolingDown(type)
                    val compatibleVariants = master?.variants?.filter {
                        // Keep codec compatibility and media kind; a lower temporary rung is usable.
                        compatible(it.format, wanted) &&
                            !(preferLower && betterThan != null && it.format.height >= 1440) &&
                            (wanted.height <= 0 || it.format.height <= wanted.height) &&
                            (betterThan == null || it.format.height > betterThan.height ||
                                (it.format.height == betterThan.height && it.format.frameRate > betterThan.frameRate))
                    }?.sortedWith(compareBy(
                        { if (preferLower && it.format.height >= 1440) 1 else 0 },
                        { abs(it.format.height - wanted.height) },
                        { abs(it.format.frameRate - wanted.frameRate) },
                        { abs(it.format.bitrate.toLong() - wanted.bitrate) },
                    ))
                    var selectedCandidate: Candidate? = null
                    if (master != null) skipped = if (compatibleVariants.isNullOrEmpty()) "no_variant" else "no_media"
                    for (selected in compatibleVariants.orEmpty()) {
                        val source = try {
                            val fetched = withTimeoutOrNull(1_500L) { fetch(selected.url) }
                            if (fetched !is HlsMediaPlaylist) skipped = if (fetched == null) "media_timeout" else "media_wrong_kind"
                            fetched as? HlsMediaPlaylist
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: IOException) {
                            // One failed rendition must not hide the healthy rungs
                            // below it, including during a background upgrade.
                            skipped = "media_${probeFailure(error)}"
                            null
                        }
                        if (source == null || source.segments.isEmpty()) {
                            if (selected.format.height >= 1440) highMisses[type] = clock()
                            continue
                        }
                        val blocked = marked(source)
                        if (blocked.lastOrNull() != false) {
                            if (selected.format.height >= 1440) highMisses[type] = clock()
                            skipped = "ad_tail"
                            signal = tailSignal(source)
                            continue
                        }
                        val probe = Feed(feed.fingerprints).also {
                            it.published.addAll(feed.published)
                            it.lastProgressMs = feed.lastProgressMs
                        }
                        val before = probe.published.lastOrNull()?.sequence
                        append(probe, source, type, blocked, contentAnchor(feed, source, blocked))
                        recoverExpiredWindow(probe, source, blocked, clock(), type, selected.format)
                        if (probe.published.lastOrNull()?.sequence != before) {
                            replacementCatalogs[type] = (replacementCatalogs[type].orEmpty() + selected.format).distinct()
                            if (selected.format.height >= 1440) highMisses.remove(type)
                            selectedCandidate = Candidate(type, selected.url, source, selected.format)
                            remember(selectedCandidate)
                            break
                        }
                        skipped = "not_aligned"
                    }
                    selectedCandidate
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    skipped = "probe_${probeFailure(error)}"
                    null
                }
                finished += type
                if (candidate == null) logSkipped(type, skipped, signal.takeIf { skipped == "ad_tail" })
                results.trySend(candidate)
            } }
            // Nothing found in time: the types still being asked are turned down by the deadline (#692).
            fun logDeadline() = types.filterNot { it in finished }.forEach { type -> logSkipped(type, "search_deadline") }
            var best: Candidate? = null
            var settleDeadline = deadline
            try {
                repeat(types.size) {
                    val remaining = settleDeadline - clock()
                    if (remaining <= 0) {
                        if (best == null) logDeadline()
                        return@coroutineScope best
                    }
                    // Retain a healthy result when slower player types time out.
                    val response = withTimeoutOrNull(remaining) { results.receive() }
                    response?.let { candidate ->
                        log.event("candidate_ready", mapOf(
                            "channel" to channel, "playerType" to candidate.playerType, "height" to candidate.format?.height,
                        ))
                        val previous = best?.format
                        val next = candidate.format
                        if (best == null || (next != null && previous != null &&
                            (next.height > previous.height || (next.height == previous.height && next.frameRate > previous.frameRate)))) {
                            best = candidate
                        }
                        if (next?.isWanted() == true) return@coroutineScope best
                        // A short grace chooses a higher healthy rung without
                        // holding playback for a slow or failing player type.
                        settleDeadline = minOf(settleDeadline, clock() + 200L)
                    }
                }
                if (best == null && clock() >= deadline && finished.size < types.size) logDeadline()
                best
            } finally { jobs.forEach { it.cancel() }; results.close() }
        }
        if (opensBreak) {
            // A main type has no wait to drop, and a lower rendition must not win the race at every break.
            val winner = found?.takeIf { waitMs(it.playerType) > 0 && it.format?.isWanted() == true }?.playerType
            val previous = lastCleanType.getAndSet(winner)
            if (previous != null && previous != winner) log.event("winner_forgotten", mapOf("channel" to channel, "playerType" to previous))
        }
        return found
    }

    private suspend fun fetch(uri: Uri): HlsPlaylist = runInterruptible(Dispatchers.IO) {
        val source = network.createDataSource()
        try {
            source.open(DataSpec(uri))
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (!Thread.currentThread().isInterrupted) {
                val size = source.read(buffer, 0, buffer.size)
                if (size == C.RESULT_END_OF_INPUT) break
                bytes.write(buffer, 0, size)
                if (bytes.size() > 512 * 1024) throw IOException("Live playlist exceeds the capture limit")
            }
            val raw = bytes.toByteArray()
            val parsed = TwitchPlaylistParserFactory().createPlaylistParser()
                .parse(source.uri ?: uri, ByteArrayInputStream(raw))
            if (parsed is HlsMediaPlaylist) rangesByPlaylist[parsed] = TwitchVaftDetector.dateRanges(raw.toString(Charsets.UTF_8))
            parsed
        } finally { val _ = runCatching { source.close() } }
    }

    companion object {
        /** How long a proxy candidate waits, so it is asked after every Twitch type. */
        const val PROXY_DELAY_MS = 1_200L

        /** Backup player types, as thiscallnet's TwitchVaftController.EXTRA_PLAYER_TYPES (ab820b2c1). */
        val EXTRA_PLAYER_TYPES = listOf("mobile_feed", "picture-by-picture", "frontpage", "channel_home_live")

        /** Twitch player types, primary first, as thiscallnet's TwitchVaftController.PLAYER_TYPES. */
        val PLAYER_TYPES = listOf("site", "popout", "mobile_web", "embed", "autoplay") + EXTRA_PLAYER_TYPES
    }
}
