package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.model.quietly
import io.github.andrianleah.xtratv.core.network.HttpReply
import io.github.andrianleah.xtratv.core.network.fetch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** OAuth device-code flow: the TV shows a code, the user confirms it at twitch.tv/activate. */
class DeviceCodeAuth(
    private val http: OkHttpClient,
    private val clientId: String = TwitchClientIds.TV,
    private val baseUrl: HttpUrl = "https://id.twitch.tv/".toHttpUrl(),
    private val nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 },
) : DeviceSignIn {
    override suspend fun start(): DeviceCode = start(listOf("user:read:follows"))

    suspend fun start(scopes: List<String>): DeviceCode {
        val body = post("oauth2/device", "client_id" to clientId, "scopes" to scopes.joinToString(" "))
        val response = json.decodeFromString<DeviceCodeResponse>(body.orThrow())
        return DeviceCode(
            deviceCode = response.deviceCode,
            userCode = response.userCode,
            verificationUri = response.verificationUri,
            expiresInSec = response.expiresIn,
            intervalSec = response.interval,
        )
    }

    override suspend fun poll(code: DeviceCode): PollResult {
        val body = post(
            "oauth2/token",
            "client_id" to clientId,
            "device_code" to code.deviceCode,
            "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
        )
        if (body.ok) return PollResult.Success(json.decodeFromString<TokenResponse>(body.text).toToken())
        val message = quietly { json.decodeFromString<ErrorResponse>(body.text).message }
        return when (message) {
            "authorization_pending" -> PollResult.Pending
            "slow_down" -> PollResult.SlowDown
            "expired_token" -> PollResult.Expired
            "access_denied" -> PollResult.Denied
            else -> throw TwitchHttpException(body.code, message ?: body.text)
        }
    }

    suspend fun refresh(refreshToken: String): AuthToken {
        val body = post(
            "oauth2/token",
            "client_id" to clientId,
            "grant_type" to "refresh_token",
            "refresh_token" to refreshToken,
        )
        return json.decodeFromString<TokenResponse>(body.orThrow()).toToken()
    }

    /** Twitch refuses [accessToken] from then on, wherever it is kept. Its documents don't say what becomes of the refresh token. */
    suspend fun revoke(accessToken: String) {
        val _ = post("oauth2/revoke", "client_id" to clientId, "token" to accessToken).orThrow()
    }

    // Twitch's TV client gets tokens with no expires_in: they never expire by time, only when Twitch rejects them (401).
    private fun TokenResponse.toToken() = AuthToken(accessToken, refreshToken, expiresIn?.let { nowEpochSec() + it } ?: Long.MAX_VALUE)

    /** The answer's text; an error when Twitch refused. */
    private fun HttpReply.orThrow(): String = if (ok) text else throw TwitchHttpException(code, text)

    private suspend fun post(path: String, vararg fields: Pair<String, String>): HttpReply {
        val form = FormBody.Builder().apply { fields.forEach { (name, value) -> add(name, value) } }.build()
        return http.fetch(Request.Builder().url(baseUrl.resolve(path)!!).post(form).build())
    }

    @Serializable
    private class DeviceCodeResponse(
        @SerialName("device_code") val deviceCode: String,
        @SerialName("user_code") val userCode: String,
        @SerialName("verification_uri") val verificationUri: String,
        @SerialName("expires_in") val expiresIn: Int,
        val interval: Int,
    )

    @Serializable
    private class TokenResponse(
        @SerialName("access_token") val accessToken: String,
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Long? = null,
    )

    @Serializable
    private class ErrorResponse(val message: String? = null)

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
