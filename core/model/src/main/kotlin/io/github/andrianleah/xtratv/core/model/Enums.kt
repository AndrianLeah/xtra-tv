package io.github.andrianleah.xtratv.core.model

/** The entry of [E] called [name]; null for no name or one that is no entry's (an old name after an update). */
inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? = enumValues<E>().find { it.name == name }
