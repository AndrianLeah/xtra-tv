package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.Dp
import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * Live streams as the 4-column grid of the mockups (Following, a category's streams): 398×344 px cards 32 px apart,
 * the third row peeking; [top] is where the grid starts below the header. Focus goes once to [focusLogin]'s card (else the first) when the grid appears; refreshes
 * never move it.
 */
@Composable
fun StreamGrid(streams: List<LiveStream>, focusLogin: String?, top: Dp = 200.px, onOpen: (LiveStream) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = Instant.now() } }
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
        contentPadding = PaddingValues(start = 116.px, end = 116.px, top = 40.px, bottom = 80.px),
        horizontalArrangement = Arrangement.spacedBy(32.px),
        verticalArrangement = Arrangement.spacedBy(26.px),
        modifier = Modifier.fillMaxSize().padding(top = top),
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


/** Placeholder cards while the list loads: dark shapes only, no animation (OLED). */
@Composable
fun StreamGridSkeleton(top: Dp = 200.px) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(start = 116.px, end = 116.px, top = 40.px),
        horizontalArrangement = Arrangement.spacedBy(32.px),
        verticalArrangement = Arrangement.spacedBy(35.px),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize().padding(top = top),
    ) {
        items(8) {
            Column(verticalArrangement = Arrangement.spacedBy(16.px)) {
                Box(Modifier.fillMaxWidth().height(224.px).background(XtraColors.Surface, RoundedCornerShape(24.px)))
                Box(Modifier.size(260.px, 24.px).background(XtraColors.Surface, RoundedCornerShape(12.px)))
                Box(Modifier.size(180.px, 20.px).background(XtraColors.Surface, RoundedCornerShape(10.px)))
            }
        }
    }
}
