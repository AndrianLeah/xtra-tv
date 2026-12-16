package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.model.Category

/**
 * Categories as the 8-column grid of the mockup "Browse — categories": 180×240 box art, `category-column` apart across and
 * `category-row` down, from [top]. Focus goes once to [focusName]'s card (else the first) when the grid appears.
 */
@Composable
fun CategoryGrid(categories: List<Category>, focusName: String?, onOpen: (Category) -> Unit, top: Dp) {
    val space = XtraTheme.space
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    val target = focusName?.takeIf { name -> categories.any { it.name == name } } ?: categories.first().name
    LaunchedEffect(Unit) {
        grid.scrollToItem(categories.indexOfFirst { it.name == target }.coerceAtLeast(0))
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(8),
        state = grid,
        contentPadding = PaddingValues(start = space.page, end = space.page, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.categoryColumn),
        verticalArrangement = Arrangement.spacedBy(space.categoryRow),
        modifier = Modifier.fillMaxSize().padding(top = top),
    ) {
        items(categories, key = { it.name }) { category ->
            CategoryCard(category, { onOpen(category) }, if (category.name == target) Modifier.focusRequester(focus) else Modifier)
        }
    }
}
