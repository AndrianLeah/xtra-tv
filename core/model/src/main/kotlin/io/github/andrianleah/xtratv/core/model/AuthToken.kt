package io.github.andrianleah.xtratv.core.model

/** A Twitch user token from the device-code sign-in. */
data class AuthToken(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtEpochSec: Long,
)
