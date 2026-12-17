package io.github.andrianleah.xtratv.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.CategoryCardShowAll
import io.github.andrianleah.xtratv.core.designsystem.ChannelTileShowAll
import io.github.andrianleah.xtratv.core.designsystem.VideoCardShowAll
import io.github.andrianleah.xtratv.core.model.SearchGroup

/** A group's name: the label over its row, and the line under its Show all. */
internal val SearchGroup.label: Int
    get() = when (this) {
        SearchGroup.Channels -> R.string.search_channels
        SearchGroup.Categories -> R.string.search_categories
        SearchGroup.Videos -> R.string.search_videos
    }

/** Show all, the last place of a group's row when the group continues: the design system's Show all of the row's own card. */
@Composable
internal fun ShowAllTile(group: SearchGroup, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.search_show_all)
    val name = stringResource(group.label)
    when (group) {
        SearchGroup.Channels -> ChannelTileShowAll(label, name, allKey(group), onClick, modifier)
        SearchGroup.Categories -> CategoryCardShowAll(label, name, onClick, modifier)
        SearchGroup.Videos -> VideoCardShowAll(label, name, onClick, modifier)
    }
}
