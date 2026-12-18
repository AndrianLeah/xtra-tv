package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    FocusGrid(
        categories, { it.name }, focusName, takeFocus, top, categoryLayout(), null,
        more, onMore, moreFailed, onRetryMore,
        placeholder = { CategoryPlaceholder(it) },
    ) { category, modifier -> CategoryCard(category, { onOpen(category) }, modifier) }
}

/** [CategoryGrid] before its first page: its box-art placeholders where its first rows go, from [top]; still, never focused. */
@Composable
fun CategoryGridSkeleton(top: Dp) = GridSkeleton(top, categoryLayout()) { CategoryPlaceholder(it) }

/** A category's placeholder: its box art's shape only, dark, still (OLED). */
@Composable
private fun CategoryPlaceholder(modifier: Modifier) =
    Box(modifier.size(XtraTheme.size.categoryWidth, XtraTheme.size.categoryHeight).background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large))
