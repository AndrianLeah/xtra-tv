package io.github.andrianleah.xtratv.core.navigation

import androidx.navigation.NavBackStackEntry
import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.coroutines.flow.StateFlow

private const val LAST_WATCHED = "lastWatched"

/** On a list's screen: the login of the stream the player showed last over it, also after zapping to another one; null before the first. */
val NavBackStackEntry.lastWatched: StateFlow<String?> get() = savedStateHandle.getStateFlow(LAST_WATCHED, null)

/** Tells the list's screen that the player over it shows [login]'s stream. */
fun NavBackStackEntry.watching(login: String) {
    savedStateHandle[LAST_WATCHED] = login
}

/**
 * The login whose card has the focus when [streams] show again: [lastWatched]'s, else [lastOpened]'s, also when the player
 * went on to a stream that is not among them (a raid, or one that left the list meanwhile).
 */
fun focusedLogin(streams: List<LiveStream>, lastWatched: String?, lastOpened: String?): String? =
    lastWatched?.takeIf { login -> streams.any { it.login == login } } ?: lastOpened
