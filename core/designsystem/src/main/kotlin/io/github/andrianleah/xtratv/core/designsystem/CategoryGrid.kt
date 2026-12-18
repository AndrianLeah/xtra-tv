package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.More

/**
 * Categories as the 8-column grid of the mockup "Browse — categories": 180×240 box art, `category-column` apart across and
 * `category-row` down, from [top]. Focus goes to [focusName]'s card (else the first) when the grid appears and each time
 * [takeFocus] turns true, never while it is false (a panel is open over it). The list keeps loading as [StreamGrid]'s does, with box art for
 * placeholders: [onMore], [more], [moreFailed], [onRetryMore].
 */
@Composable
fun CategoryGrid(
    categories: List<Category>,
    focusName: String?,
    onOpen: (Category) -> Unit,
    top: Dp,
    takeFocus: Boolean = true,
    more: More = More.End,
    onMore: () -> Unit = {},
    moreFailed: String = "",
    onRetryMore: () -> Unit = {},
) {
    val space = XtraTheme.space
    val focus = rememberGridFocus(categories, { it.name }, focusName, takeFocus, COLUMNS, more, onMore)
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = focus.state,
        contentPadding = PaddingValues(start = space.page, end = space.page, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.categoryColumn),
        verticalArrangement = Arrangement.spacedBy(space.categoryRow),
        modifier = Modifier.fillMaxSize().padding(top = top),
    ) {
        items(categories, key = { it.name }) { category ->
            CategoryCard(category, { onOpen(category) }, focus.card(category.name))
        }
        moreRow(more, COLUMNS, space.categoryRow, moreFailed, onRetryMore, focus) { CategoryPlaceholder(it) }
    }
}

/** [CategoryGrid] before its first page: its box-art placeholders where its first rows go, from [top]; still, never focused. */
@Composable
fun CategoryGridSkeleton(top: Dp) {
    val space = XtraTheme.space
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        contentPadding = PaddingValues(start = space.page, end = space.page),
        horizontalArrangement = Arrangement.spacedBy(space.categoryColumn),
        verticalArrangement = Arrangement.spacedBy(space.categoryRow),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize().padding(top = top),
    ) {
        items(COLUMNS * SKELETON_ROWS) { CategoryPlaceholder(Modifier.testTag(GRID_PLACEHOLDER)) }
    }
}

/** A category's placeholder: its box art's shape only, dark, still (OLED). */
@Composable
private fun CategoryPlaceholder(modifier: Modifier) =
    Box(modifier.size(XtraTheme.size.categoryWidth, XtraTheme.size.categoryHeight).background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large))

/** Eight box arts across. */
private const val COLUMNS = 8
