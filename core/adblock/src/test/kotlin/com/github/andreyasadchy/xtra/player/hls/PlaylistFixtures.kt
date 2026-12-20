package com.github.andreyasadchy.xtra.player.hls

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.hls.playlist.HlsPlaylist
import java.io.ByteArrayInputStream
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Program time of segment 0 in the fixtures, in microseconds. */
internal const val EPOCH_US = 1_800_000_000_000_000L

/** A Twitch-like live media playlist of 2 s segments; [ads] get the "Amazon" title and `vaft<N>.ts` names. */
internal fun media(indices: IntRange, ads: Set<Int> = emptySet(), extraTags: String = ""): String = buildString {
    appendLine("#EXTM3U")
    appendLine("#EXT-X-TARGETDURATION:2")
    appendLine("#EXT-X-MEDIA-SEQUENCE:${indices.first}")
    if (extraTags.isNotEmpty()) appendLine(extraTags)
    appendLine("#EXT-X-PROGRAM-DATE-TIME:${Instant.ofEpochMilli((EPOCH_US + indices.first * 2_000_000L) / 1000)}")
    indices.forEach { index ->
        appendLine("#EXTINF:2.000,${if (index in ads) "Amazon|123" else "live"}")
        appendLine("${if (index in ads) "vaft" else "s"}$index.ts")
    }
}

internal fun isoAt(segment: Int): String = Instant.ofEpochMilli((EPOCH_US + segment * 2_000_000L) / 1000).toString()

internal fun parse(text: String, uri: Uri): HlsPlaylist =
    TwitchPlaylistParserFactory().createPlaylistParser().parse(uri, ByteArrayInputStream(text.toByteArray()))

/** Serves playlists by last path segment and deterministic bytes for media segments of the same name. */
internal class FakeNetwork : DataSource.Factory {
    val playlists = ConcurrentHashMap<String, String>()

    /** Served for any playlist name missing from [playlists]. */
    @Volatile var fallback: String? = null

    /** File names that fail to open, like an offline rendition. */
    val failures: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** How many times each file name was opened. */
    val opens = ConcurrentHashMap<String, AtomicInteger>()

    /** File names that take this long (ms) to open, like a slow server. */
    val delays = ConcurrentHashMap<String, Long>()

    /** File names whose delay, when the thread is interrupted, fails with an IOException, as OkHttp's reads do. */
    val interruptedAsIo: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Called with each file name as it is opened, before its delay. */
    @Volatile var onOpen: (String) -> Unit = {}

    fun opened(predicate: (String) -> Boolean): Int = opens.filterKeys(predicate).values.sumOf { it.get() }

    override fun createDataSource(): DataSource = object : DataSource {
        private var opened: Uri? = null
        private var bytes = byteArrayOf()
        private var offset = 0
        override fun addTransferListener(transferListener: TransferListener) = Unit
        override fun getUri(): Uri? = opened
        override fun open(dataSpec: DataSpec): Long {
            opened = dataSpec.uri
            val name = dataSpec.uri.lastPathSegment.orEmpty()
            opens.getOrPut(name) { AtomicInteger() }.incrementAndGet()
            onOpen(name)
            delays[name]?.let {
                try {
                    Thread.sleep(it)
                } catch (error: InterruptedException) {
                    if (name in interruptedAsIo) throw java.io.InterruptedIOException("interrupted: $name")
                    throw error
                }
            }
            if (name in failures) throw java.io.IOException("offline: $name")
            bytes = if (name.endsWith(".m3u8")) {
                (playlists[name] ?: fallback ?: throw java.io.IOException("no fixture for $name")).toByteArray()
            } else {
                ByteArray(65_536) { (name.hashCode() + it).toByte() }
            }
            offset = 0
            return bytes.size.toLong()
        }
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (this.offset == bytes.size) return C.RESULT_END_OF_INPUT
            val size = minOf(length, bytes.size - this.offset)
            bytes.copyInto(buffer, offset, this.offset, this.offset + size)
            this.offset += size
            return size
        }
        override fun close() = Unit
    }
}
