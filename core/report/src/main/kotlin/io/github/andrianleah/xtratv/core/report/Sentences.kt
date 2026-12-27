package io.github.andrianleah.xtratv.core.report

// The names code has, which nobody writes: a class with its package, a type, a method with what it takes.
private const val NAME = """[\w$]+"""
private const val CLASS = """$NAME(?:\.$NAME)+"""

/** A class as a release has it: R8 leaves two or three letters, and no package. */
private const val ANY_CLASS = """(?:$CLASS|[a-z][a-z0-9]{0,2})"""
private const val TYPE = """$NAME(?:\.$NAME)*(?:\[])*"""
private const val METHOD = """$TYPE $CLASS\((?:$TYPE(?:, $TYPE)*)?\)"""
private const val NUMBER = """-?\d{1,10}"""

/**
 * The sentences in which Android and Kotlin speak of code alone, each with its whole shape. A message that isn't one of
 * them may hold a title, a name or an address. What stands in the first group is said, or all of it where there is none.
 */
private val SHAPES = listOf(
    "Attempt to invoke (?:virtual|interface|direct|static|super) method '$METHOD' on a null object reference(?: in method '$METHOD')?",
    "Attempt to (?:read from|write to) field '$TYPE $CLASS' on a null object reference(?: in method '$METHOD')?",
    "Attempt to (?:get length of|read from|write to) null array(?: in method '$METHOD')?",
    "Index: $NUMBER, Size: $NUMBER",
    "Index $NUMBER out of bounds for length $NUMBER",
    "length=$NUMBER; index=$NUMBER",
    "fromIndex: $NUMBER > toIndex: $NUMBER",
    "toIndex = $NUMBER",
    """$ANY_CLASS cannot be cast to $ANY_CLASS""",
    """Failed to allocate a \d{1,12} byte allocation with \d{1,12} free bytes and \d{1,12}[KMG]?B until OOM""" +
        """(?:, target footprint \d{1,12}, growth limit \d{1,12})?""",
    """pthread_create \(\d{1,9}KB stack\) failed: Try again""",
    "lateinit property $NAME has not been initialized",
    "Parameter specified as non-null is null: method $CLASS, parameter $NAME",
    """(No (?:virtual|interface|direct|static|super) method [\w$<>]+\([\w$/;\[]*\)[\w$/;\[]+ in class L[\w$/]+; or its super classes)""" +
        """(?: \(declaration of '[\w.$]+' appears in \S+\))?""",
).map(::Regex)

/** What may be said of a [message] of an error, or null: see [SHAPES]. */
internal fun sentence(message: String?): String? {
    if (message == null || message.length > LONGEST) return null
    val said = SHAPES.firstNotNullOfOrNull { it.matchEntire(message) } ?: return null
    return said.groupValues.getOrNull(1) ?: said.value
}

private const val LONGEST = 1_000
