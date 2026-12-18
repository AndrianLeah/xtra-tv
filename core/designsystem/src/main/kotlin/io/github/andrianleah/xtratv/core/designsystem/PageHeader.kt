package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The header a channel's and a category's page draw as their title: one row from the title's top to content-top, `page`
 * from the right, its parts `row-x` apart. The [picture] gets the modifier that puts its bottom on content-top: it rises
 * above the row. The [lines] go `group` apart in the room left; taller than the row, a line of a larger font is not cut,
 * as the room under it is the gap above the tabs. The [actions] take their width first, so a long name is cut instead
 * of going under them.
 */
@Composable
fun PageHeader(
    picture: @Composable (Modifier) -> Unit,
    lines: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val space = XtraTheme.space
    Row(
        Modifier.fillMaxWidth().padding(end = space.page).height(space.contentTop - space.titleTop),
        horizontalArrangement = Arrangement.spacedBy(space.rowX),
    ) {
        picture(Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true))
        Column(Modifier.weight(1f).wrapContentHeight(Alignment.Top, unbounded = true), verticalArrangement = Arrangement.spacedBy(space.group), content = lines)
        actions()
    }
}
