package io.github.andrianleah.xtratv.core.twitch

import java.io.IOException

/** Twitch answered with an HTTP error that the caller cannot recover from. */
class TwitchHttpException(val code: Int, message: String) : IOException("HTTP $code: $message")
