package io.github.andrianleah.xtratv.core.twitch

import java.io.IOException

/** Twitch answered (with code 200), but with an error or nothing at all in place of what was asked: not "it is not there". */
class TwitchGqlException(message: String) : IOException(message)
