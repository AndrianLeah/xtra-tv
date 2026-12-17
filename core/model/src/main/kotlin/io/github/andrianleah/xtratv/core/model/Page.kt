package io.github.andrianleah.xtratv.core.model

/** One page of a list; [next] is the cursor of the one after it, null at the end. */
data class Page<T>(val items: List<T>, val next: String?)

/** What follows a list's loaded items. */
enum class More { Idle, Loading, Failed, End }
