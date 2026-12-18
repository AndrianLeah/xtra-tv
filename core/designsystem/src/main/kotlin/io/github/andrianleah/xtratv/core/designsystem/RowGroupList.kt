package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.model.More

/**
 * Rows of one group in a single column, from [top] under their box, `group` apart (the channel's schedule): the grids'
 * body ([FocusGrid]) with one column and no next page. Each [row] is told apart by its [key], which is also its test tag,
 * and told whether it begins ([first]) or ends ([last]) the group; it gets the modifier to put on its root. The first row
 * takes the focus when the list shows and [takeFocus] is true, and each time it turns true. [tag] is the list's test tag.
 * [items] is not empty.
 */
@Composable
fun <T> RowGroupList(
    items: List<T>,
    key: (T) -> String,
    takeFocus: Boolean,
    top: Dp,
    tag: String,
    row: @Composable (item: T, first: Boolean, last: Boolean, modifier: Modifier) -> Unit,
) {
    val layout = XtraTheme.space.let { GridLayout(1, 0.dp, it.group, topRoom = true) }
    FocusGrid(
        items, key, focusKey = null, takeFocus = takeFocus, top = top, layout = layout, tag = tag,
        more = More.End, onMore = {}, moreFailed = "", onRetryMore = {}, placeholder = {},
    ) { item, modifier ->
        val id = key(item)
        row(item, id == key(items.first()), id == key(items.last()), Modifier.testTag(id).then(modifier))
    }
}
