package io.github.andrianleah.xtratv.core.model

/** The code the user enters at [verificationUri] to sign this device in. */
data class DeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresInSec: Int,
    val intervalSec: Int,
)
