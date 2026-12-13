package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamCard
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.formatUptime
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import kotlinx.coroutines.delay
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

@Composable
fun FollowingScreen(onOpen: (login: String) -> Unit, onSignedOut: () -> Unit, viewModel: FollowingViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Refresh only while the screen is visible; coming back from a stream reloads at once.
    LifecycleStartEffect(viewModel) {
        viewModel.start()
        onStopOrDispose { viewModel.stop() }
    }
    LaunchedEffect(state) { if (state == FollowingState.SignedOut) onSignedOut() }
    FollowingContent(
        state = state,
        lastOpened = viewModel.lastOpened,
        onOpen = { stream ->
            viewModel.opened(stream.login)
            onOpen(stream.login)
        },
        onRetry = viewModel::retry,
    )
}

/** Mockups "Following", "Following · loading", "Following · nobody live" and "Following · can't reach Twitch". */
@Composable
internal fun FollowingContent(state: FollowingState, lastOpened: String?, onOpen: (LiveStream) -> Unit, onRetry: () -> Unit) {
    val topNav = LocalTopNav.current
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Text(stringResource(R.string.following_title), style = XtraType.display(64), color = XtraColors.Text, modifier = Modifier.absoluteOffset(116.px, 84.px))
        if (state is FollowingState.Live) {
            Text(
                pluralStringResource(R.plurals.following_live_count, state.streams.size, state.streams.size),
                style = XtraType.body(26), color = XtraColors.Secondary, modifier = Modifier.absoluteOffset(120.px, 168.px),
            )
        }
        if (topNav.items.isNotEmpty()) {
            TopNavigation(
                items = topNav.items, selected = FollowingRoute, onSelect = { topNav.navigate(it.route) },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 92.px, end = 113.px),
            )
        }
        when (state) {
            FollowingState.Loading -> Skeleton()
            is FollowingState.Live -> Grid(state.streams, lastOpened, onOpen)
            FollowingState.NobodyLive -> StateMessage(
                DesignR.drawable.ic_following,
                stringResource(R.string.following_none_title),
                stringResource(R.string.following_none_body),
                Modifier.absoluteOffset(560.px, 330.px),
            )
            is FollowingState.Unreachable -> {
                val focus = remember { FocusRequester() }
                StateMessage(
                    DesignR.drawable.ic_info,
                    stringResource(R.string.following_unreachable_title),
                    stringResource(R.string.following_unreachable_body, state.retryInSec),
                    Modifier.absoluteOffset(560.px, 330.px),
                ) {
                    PillButton(stringResource(R.string.following_retry), onRetry, Modifier.focusRequester(focus))
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
            FollowingState.SignedOut -> Unit
        }
    }
}

@Composable
private fun Grid(streams: List<LiveStream>, lastOpened: String?, onOpen: (LiveStream) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = Instant.now() } }
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    val target = lastOpened?.takeIf { login -> streams.any { it.login == login } } ?: streams.first().login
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
        verticalArrangement = Arrangement.spacedBy(35.px),
        modifier = Modifier.fillMaxSize().padding(top = 200.px),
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
private fun Skeleton() {
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(start = 116.px, end = 116.px, top = 40.px),
        horizontalArrangement = Arrangement.spacedBy(32.px),
        verticalArrangement = Arrangement.spacedBy(35.px),
        userScrollEnabled = false,
        modifier = Modifier.fillMaxSize().padding(top = 200.px),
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
