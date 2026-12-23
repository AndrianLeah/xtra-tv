package io.github.andrianleah.xtratv.core.twitch

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

class MasterResultTest {
    /** The log says what kind of failure it was: an address or Twitch's answer, which the message can hold, never gets there. */
    @Test
    fun theOutcomeIsAKindAndNeverAMessage() {
        val secret = "failed to connect to usher.ttvnw.net/1.2.3.4"
        val outcomes = mapOf(
            MasterResult.Ready("https://usher.ttvnw.net/luna.m3u8?token=x") to "ready",
            MasterResult.Offline to "offline",
            MasterResult.Failed(TwitchHttpException(403, secret)) to "http_403",
            MasterResult.Failed(TwitchGqlException(secret)) to "gql",
            MasterResult.Failed(UnknownHostException(secret)) to "dns",
            MasterResult.Failed(SocketTimeoutException(secret)) to "timeout",
            MasterResult.Failed(ConnectException(secret)) to "connect",
            MasterResult.Failed(SSLHandshakeException(secret)) to "tls",
            MasterResult.Failed(IOException(secret, ConnectException(secret))) to "connect",
            MasterResult.Failed(IOException(secret)) to "io",
            MasterResult.Failed(IllegalStateException(secret)) to "other",
        )
        outcomes.forEach { (result, said) -> assertEquals(said, result.outcome()) }
    }
}
