package io.github.andrianleah.xtratv.core.report

/** A line of Android's log: which process wrote it, under which name, and what. */
private val LINE = Regex("""\S+ \S+ +(\d+) +\d+ F (\S+) *: (.*)""")
private val FATAL = Regex("""Fatal signal \d+ \((SIG\w+)\).*""")
private val SIGNAL = Regex("""signal \d+ \((SIG\w+)\).*""")
private val PROCESS = Regex("""pid: (\d+), .*""")

/**
 * A place in native code: its address, the file it is in and the function, where Android knows it. What is only memory has a
 * name that may be several words.
 */
private val PLACE = Regex(
    """ *#\d+ pc ([0-9a-f]+) +(<[^>]*>|\[[^]]*]|/dev/ashmem/.+?(?= \(deleted\))|\S+)(?: \(deleted\))?(?: \(offset \w+\))?(?: \((?!BuildId: )(.+?)\))?(?: \(BuildId: \w+\))?""",
)

/** The names that the page of the site takes for a file. */
private val FILE = Regex("""[\w+-]+\.[\w.+-]+|(?:app_process|linker)\d*|dalvik-(?:zygote-)?jit-code-cache""")

/**
 * The error in native code that closed the process [pid], from Android's [log] of crashes: its signal, then each place as
 * Android writes it, a library by its name alone. Null when the log has none. What the code said as it gave up is left out,
 * since that may be anything, and so is the name of the thread.
 */
internal fun nativeTrace(log: String, pid: Int): Trace? {
    var lines: MutableList<String>? = null
    var ofIt = false
    for (line in log.lineSequence()) {
        val (writer, name, text) = LINE.matchEntire(line)?.destructured ?: continue
        when (name) {
            // The process itself, before Android looks at it.
            "libc" -> if (writer == "$pid") FATAL.matchEntire(text)?.let { lines = mutableListOf(it.groupValues[1]) }
            "DEBUG" -> {
                PROCESS.matchEntire(text)?.let { ofIt = it.groupValues[1] == "$pid" }
                if (ofIt) {
                    if (lines == null) SIGNAL.matchEntire(text)?.let { lines = mutableListOf(it.groupValues[1]) }
                    PLACE.matchEntire(text)?.let { lines?.add(lineOf(it)) }
                }
            }
        }
    }
    return lines?.let(::Trace)
}

private fun lineOf(place: MatchResult): String {
    val (address, file, function) = place.destructured
    val name = when {
        // Android's own piece of code in every process: it has no file, and an address that says nothing.
        file.startsWith("[vdso") -> "[vdso]"
        else -> file.trimEnd(']').substringAfterLast('/').substringAfterLast('!').takeIf(FILE::matches) ?: "an unknown place"
    }
    return "at $name ${function.ifEmpty { address }}"
}
