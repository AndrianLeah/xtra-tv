package io.github.andrianleah.xtratv.core.network

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException

/** An answer read whole: every one the app asks for but a download is small. */
class HttpReply(val code: Int, val text: String) {
    val ok: Boolean get() = code in 200..299
}

/**
 * The app's one client. OkHttp sends 5 requests at a time to one host and queues the rest: too few for an ad break, when
 * the splicer asks Twitch for every player type at once and the first clean copy wins.
 */
fun appHttpClient(): OkHttpClient = OkHttpClient.Builder().dispatcher(Dispatcher().apply { maxRequestsPerHost = MAX_REQUESTS_PER_HOST }).build()

/**
 * Sends [request] and reads the answer, whatever its code. A coroutine cancelled meanwhile goes on at once and its request
 * is cancelled: `execute()` would hold it, and every time limit around it, until the server answered.
 */
suspend fun OkHttpClient.fetch(request: Request): HttpReply = suspendCancellableCoroutine { waiting ->
    val call = newCall(request)
    waiting.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) = waiting.resumeWith(Result.failure(e))

        // Read here, on OkHttp's thread: reading blocks too.
        override fun onResponse(call: Call, response: Response) =
            waiting.resumeWith(runCatching { response.use { HttpReply(it.code, it.body.string()) } })
    })
}

/**
 * Sends [request] and gives [read] the answer to take in pieces, on the caller's thread, which may block: for a download.
 * A coroutine cancelled meanwhile closes the connection, so a [read] that waits for data ends at once.
 */
suspend fun <T> OkHttpClient.stream(request: Request, read: suspend (Response) -> T): T = coroutineScope {
    val call = newCall(request)
    val closer = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            call.cancel()
        }
    }
    try {
        call.execute().use { read(it) }
    } catch (e: IOException) {
        ensureActive() // the connection closed by the cancellation is that, not a failure
        throw e
    } finally {
        closer.cancel()
    }
}

internal const val MAX_REQUESTS_PER_HOST = 32
