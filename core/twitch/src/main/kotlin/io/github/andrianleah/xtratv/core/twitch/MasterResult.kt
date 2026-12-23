package io.github.andrianleah.xtratv.core.twitch

import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

sealed interface MasterResult {
    data class Ready(val url: String) : MasterResult
    data object Offline : MasterResult
    data class Failed(val error: Throwable) : MasterResult
}

/**
 * How it went, for the log: a failure's kind in the ad splicer's words, never its message, which can hold an address or
 * Twitch's whole answer.
 */
fun MasterResult.outcome(): String = when (this) {
    is MasterResult.Ready -> "ready"
    MasterResult.Offline -> "offline"
    is MasterResult.Failed -> generateSequence(error) { it.cause }.take(8).firstNotNullOfOrNull(::kind) ?: if (error is IOException) "io" else "other"
}

private fun kind(failure: Throwable): String? = when (failure) {
    is TwitchHttpException -> "http_${failure.code}"
    is TwitchGqlException -> "gql"
    is UnknownHostException -> "dns"
    is SocketTimeoutException -> "timeout"
    is ConnectException -> "connect"
    is SSLException -> "tls"
    else -> null
}
