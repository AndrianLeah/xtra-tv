package io.github.andrianleah.xtratv.core.model

/** What a list that loads page after page shows. */
sealed interface Paged<out T> {
    data object Loading : Paged<Nothing>

    data class Ready<T>(val items: List<T>, val more: More) : Paged<T>

    data object Empty : Paged<Nothing>

    data object Unreachable : Paged<Nothing>
}
