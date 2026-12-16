package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * Live streams as the 4-column grid of the mockups (Following, a category's streams): the cards of `card/stream`
 * `grid-column` apart across and `grid-row` down, the third row peeking; [top] is where the first row starts under the top of the box the grid is in
 * (a screen's content, under `content-top`): the grid reaches `grid-top` above that for the focused card's container. Focus goes once to [focusLogin]'s card (else the first) when the grid appears; refreshes
 * never move it.
 */
@Composable
fun StreamGrid(streams: List<LiveStream>, focusLogin: String?, top: Dp = 0.dp, onOpen: (LiveStream) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = Instant.now() } }
    val space = XtraTheme.space
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    val target = focusLogin?.takeIf { login -> streams.any { it.login == login } } ?: streams.first().login
    // Focus once when the grid appears (on the card just closed, or the first): refreshes must not move it.
    LaunchedEffect(Unit) {
        grid.scrollToItem(streams.indexOfFirst { it.login == target }.coerceAtLeast(0))
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = grid,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.gridRow),
        modifier = Modifier.fillMaxSize().viewportAt(top - space.gridTop),
    ) {
        items(streams, key = { it.login }) { stream ->
            StreamCard(
                stream = stream,
                viewers = formatViewers(stream.viewers, locale),
                uptime = formatUptime(stream.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }, now),
                onClick = { onOpen(stream) },
                modifier = Modifier.testTag("card-${stream.login}").then(if (stream.login == target) Modifier.focusRequester(focus) else Modifier),
            )
        }
    }
}


/** The grid's viewport starts [offset] under the box it is in, or above it when [offset] is negative; the grid keeps the box's bottom. */
private fun Modifier.viewportAt(offset: Dp): Modifier = layout { measurable, constraints ->
    val shift = offset.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, (constraints.maxHeight - shift).coerceAtLeast(0)))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, shift) }
}

/** Placeholder cards while the list loads: dark shapes only, no animation (OLED). */
@Composable
fun StreamGridSkeleton(top: Dp = 0.dp) {
    val space = XtraTheme.space
    val size = XtraTheme.size
    val colors = MaterialTheme.colorScheme
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.gridRow),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize().viewportAt(top - space.gridTop),
    ) {
        items(8) {
            Column(Modifier.height(size.cardStream), verticalArrangement = Arrangement.spacedBy(space.cardText)) {
                Box(Modifier.fillMaxWidth().height(size.cardPreview).background(colors.surfaceContainerLow, MaterialTheme.shapes.large))
                Box(Modifier.fillMaxWidth(NAME).height(size.cardSkeletonLine).background(colors.surfaceContainerLow, MaterialTheme.shapes.small))
                Box(Modifier.fillMaxWidth(CATEGORY).height(size.cardSkeletonLine).background(colors.surfaceContainerLow, MaterialTheme.shapes.small))
            }
        }
    }
}

/** How much of the card's width the placeholder of its name and of its category take: proportions, not lengths. */
private const val NAME = 0.65f
private const val CATEGORY = 0.45f
