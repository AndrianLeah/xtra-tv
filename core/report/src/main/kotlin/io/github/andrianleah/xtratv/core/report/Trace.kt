package io.github.andrianleah.xtratv.core.report

import java.util.Collections
import java.util.IdentityHashMap

/** An error, or a signal, and where in the code it came: a line for each. */
class Trace(val lines: List<String>)

/** This error without what it says of itself, except for a [sentence]. What caused it comes first, then what that was wrapped in. */
fun Throwable.trace(): Trace {
    val met = Collections.newSetFromMap(IdentityHashMap<Throwable, Boolean>())
    val outermostFirst = generateSequence(this) { it.cause }.takeWhile(met::add).toList()
    var inside = emptyList<StackTraceElement>()
    val lines = outermostFirst.asReversed().flatMapIndexed { index, error ->
        val places = error.stackTrace.asList()
        val shared = places.asReversed().zip(inside.asReversed()).takeWhile { (one, other) -> one == other }.size
        inside = places
        val name = error.javaClass.name + sentence(error.message)?.let { ": $it" }.orEmpty()
        listOf(if (index == 0) name else "wrapped in $name") + places.dropLast(shared).map { it.line() }
    }
    return Trace(lines)
}

/** Without the file: in a release it is the name of the list that gives the line its number back, the same everywhere. */
private fun StackTraceElement.line() = "at $className.$methodName" + when {
    isNativeMethod -> ":native"
    lineNumber >= 0 -> ":$lineNumber"
    else -> ""
}
