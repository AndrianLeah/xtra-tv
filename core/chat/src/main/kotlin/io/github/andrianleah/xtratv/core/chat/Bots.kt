package io.github.andrianleah.xtratv.core.chat

private val KNOWN_BOTS = setOf(
    "nightbot", "streamelements", "fossabot", "moobot", "streamlabs", "wizebot", "sery_bot", "soundalerts", "kofistreambot", "botrixoficial",
)

/** The common chat bots, so their messages can be hidden. */
fun isKnownBot(login: String): Boolean = login.lowercase() in KNOWN_BOTS
