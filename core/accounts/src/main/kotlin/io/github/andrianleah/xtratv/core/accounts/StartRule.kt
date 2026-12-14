package io.github.andrianleah.xtratv.core.accounts

/** Where the app opens: Sign in, "Who's watching?", or straight in as one person. */
sealed interface StartScreen {
    data object SignIn : StartScreen
    data object WhoIsWatching : StartScreen
    data class Enter(val personId: String) : StartScreen
}

/**
 * Nobody → Sign in; the "At start" person, or the only person, straight in (never one who must sign in again);
 * otherwise "Who's watching?".
 */
fun startScreen(people: List<Person>, atStart: AtStart): StartScreen {
    if (people.isEmpty()) return StartScreen.SignIn
    val fixed = (atStart as? AtStart.OpenAs)?.let { choice -> people.find { it.id == choice.personId } }
    if (fixed != null && !fixed.needsSignIn) return StartScreen.Enter(fixed.id)
    val only = people.singleOrNull()
    if (only != null && !only.needsSignIn) return StartScreen.Enter(only.id)
    return StartScreen.WhoIsWatching
}

/** Coming back after this long away (the TV slept, or Home and back later) counts as a start (Andrian, 2026-12-14). */
const val START_AGAIN_AFTER_MS = 1_800_000L

fun startsAgain(awayMs: Long): Boolean = awayMs >= START_AGAIN_AFTER_MS
