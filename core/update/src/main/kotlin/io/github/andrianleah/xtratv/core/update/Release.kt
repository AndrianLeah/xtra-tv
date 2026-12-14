package io.github.andrianleah.xtratv.core.update

/** A published release: its version, its notes as short lines, and its APK. */
data class Release(val version: Version, val notes: List<String>, val apkUrl: String, val apkSize: Long)

/** The newest published release; null when there is none, or it carries no APK or no plain version. */
fun interface ReleaseSource {
    suspend fun latest(): Release?
}

private const val MAX_NOTES = 6

/** A release body as dialog lines: list items and plain lines, without headings, empty lines or markers; at most 6. */
fun releaseNotes(body: String?): List<String> = body.orEmpty().lineSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") }
    .map { it.removePrefix("- ").removePrefix("* ").trim() }
    .filter { it.isNotEmpty() }
    .take(MAX_NOTES)
    .toList()
