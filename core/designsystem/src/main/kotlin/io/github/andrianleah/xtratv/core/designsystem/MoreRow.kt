package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.model.More

/**
 * What follows a grid's cards while its next page loads or failed (mockups "Browse — Live, the next channels loading below"
 * and "… didn't load, Try again focused"):
 * - [More.Loading]: a row's worth of [placeholder] cards ([columns]) after the last card, which never take the focus; they
 *   sit as cards do, the grid's own [rowGap] under the last row;
 * - [More.Failed]: a row across the grid with [failed] and Try again under it, reached with Down from the last row; Try
 *   again gives the focus back to the card it came from ([GridFocus.back]), then calls [onRetry].
 * Idle and End show nothing.
 */
internal fun LazyGridScope.moreRow(
    more: More,
    columns: Int,
    rowGap: Dp,
    failed: String,
    onRetry: () -> Unit,
    focus: GridFocus,
    placeholder: @Composable (Modifier) -> Unit,
) {
    when (more) {
        More.Loading -> items(columns, key = { "$PLACEHOLDER$it" }, contentType = { PLACEHOLDER }) { placeholder(Modifier.testTag("more-placeholder")) }
        More.Failed -> item(key = FAILED, span = { GridItemSpan(maxLineSpan) }, contentType = FAILED) { MoreFailed(failed, rowGap, onRetry, focus) }
        More.Idle, More.End -> Unit
    }
}

/**
 * [text] centred, `more-top` under the last row of cards (the grid's [rowGap] already lies between them), and Try again
 * `more-button` under it.
 */
@Composable
private fun MoreFailed(text: String, rowGap: Dp, onRetry: () -> Unit, focus: GridFocus) {
    val space = XtraTheme.space
    Column(
        Modifier.fillMaxWidth().padding(top = (space.moreTop - rowGap).coerceAtLeast(0.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(space.moreButton),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = XtraTheme.colors.onSurfaceMeta,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("more-failed"),
        )
        PillButton(
            stringResource(R.string.designsystem_more_retry),
            onClick = {
                focus.back()
                onRetry()
            },
            modifier = Modifier.testTag("more-retry").onFocusChanged { if (it.isFocused) focus.leftCards() },
            size = PillButtonSize.Large,
        )
    }
}

/** Keys of what follows the cards: never a login, a category's name or a card's key. */
private const val PLACEHOLDER = "xtra:more:placeholder:"
private const val FAILED = "xtra:more:failed"

/**
 * Before a grid's first page ([TileGridSkeleton], [CategoryGridSkeleton], [CardGridSkeleton]): this many rows of the
 * placeholders its next page shows, each tagged [GRID_PLACEHOLDER].
 */
internal const val SKELETON_ROWS = 2
internal const val GRID_PLACEHOLDER = "grid-placeholder"
