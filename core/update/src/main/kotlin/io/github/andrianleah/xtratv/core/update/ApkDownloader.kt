package io.github.andrianleah.xtratv.core.update

import io.github.andrianleah.xtratv.core.network.stream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

sealed interface Download {
    data class Progress(val bytes: Long, val total: Long) : Download
    data class Done(val file: File) : Download
    data class Failed(val bytes: Long, val total: Long) : Download
}

/**
 * Downloads a release's APK into [dir] (the app's cache), reporting progress every 256 KB. It is [Download.Done] only
 * when the whole file arrived; anything else deletes what was written.
 */
class ApkDownloader(private val http: OkHttpClient, private val dir: File) : ReleaseDownloader {
    override fun download(release: Release): Flow<Download> = flow {
        dir.mkdirs()
        val file = File(dir, "xtra-tv-${release.version}.apk")
        val total = release.apkSize
        var bytes = 0L
        try {
            http.stream(Request.Builder().url(release.apkUrl).build()) { response ->
                if (!response.isSuccessful) throw IOException("download answered ${response.code}")
                response.body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER)
                        var nextReport = STEP
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            bytes += read
                            if (bytes >= nextReport) {
                                emit(Download.Progress(bytes, total))
                                nextReport = bytes + STEP
                            }
                        }
                    }
                }
            }
            if (bytes == total) {
                emit(Download.Done(file))
            } else {
                file.delete()
                emit(Download.Failed(bytes, total))
            }
        } catch (e: CancellationException) {
            file.delete()
            throw e
        } catch (e: IOException) {
            file.delete()
            emit(Download.Failed(bytes, total))
        }
    }.flowOn(Dispatchers.IO)

    /** Deletes APKs left by an earlier run (an install that never started, or the app closed mid-download). */
    override fun clean() {
        dir.listFiles()?.filter { it.name.endsWith(".apk") }?.forEach { it.delete() }
    }

    private companion object {
        const val BUFFER = 64 * 1024
        const val STEP = 256 * 1024L
    }
}
