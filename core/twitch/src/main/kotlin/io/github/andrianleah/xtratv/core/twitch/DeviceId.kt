package io.github.andrianleah.xtratv.core.twitch

import kotlin.random.Random

/** A new device id, as Twitch's own apps make them: 32 hex digits. */
fun newDeviceId(): String = (1..32).map { "0123456789abcdef"[Random.nextInt(16)] }.joinToString("")
