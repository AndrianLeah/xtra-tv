package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged

/**
 * A list that loads page after page, by its state: [loading] while the first page comes, [ready] with the items and what
 * follows them, [empty] when there are none, [unreachable] when the first page failed.
 */
@Composable
fun <T> PagedContent(
    state: Paged<T>,
    loading: @Composable () -> Unit,
    empty: @Composable () -> Unit,
    unreachable: @Composable () -> Unit,
    ready: @Composable (items: List<T>, more: More) -> Unit,
) {
    when (state) {
        Paged.Loading -> loading()
        is Paged.Ready -> ready(state.items, state.more)
        Paged.Empty -> empty()
        Paged.Unreachable -> unreachable()
    }
}
