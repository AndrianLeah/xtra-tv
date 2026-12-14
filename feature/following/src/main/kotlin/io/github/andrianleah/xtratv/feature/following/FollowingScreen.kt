package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * [onOpen]: a stream and the list it was opened from. [lastWatched]: the stream the player showed last (it may have
 * zapped away from the one opened); its card has the focus on return.
 */
@Composable
fun FollowingScreen(
    onOpen: (LiveStream, List<LiveStream>) -> Unit,
    onSignedOut: () -> Unit,
    lastWatched: String? = null,
    viewModel: FollowingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Refresh only while the screen is visible; coming back from a stream reloads at once.
    LifecycleStartEffect(viewModel) {
        viewModel.start()
        onStopOrDispose { viewModel.stop() }
    }
    LaunchedEffect(state) { if (state == FollowingState.SignedOut) onSignedOut() }
    FollowingContent(
        state = state,
        lastOpened = lastWatched ?: viewModel.lastOpened,
        onOpen = { stream, list ->
            viewModel.opened(stream.login)
            onOpen(stream, list)
        },
        onRetry = viewModel::retry,
    )
}

/** Mockups "Following", "Following · loading", "Following · nobody live" and "Following · can't reach Twitch". */
@Composable
internal fun FollowingContent(state: FollowingState, lastOpened: String?, onOpen: (LiveStream, List<LiveStream>) -> Unit, onRetry: () -> Unit) {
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
                person = topNav.person, onPerson = topNav.onPerson,
            )
        }
        when (state) {
            FollowingState.Loading -> StreamGridSkeleton()
            is FollowingState.Live -> StreamGrid(state.streams, lastOpened) { onOpen(it, state.streams) }
            FollowingState.NobodyLive -> {
                val focus = remember { FocusRequester() }
                StateMessage(
                    DesignR.drawable.ic_following,
                    stringResource(R.string.following_none_title),
                    stringResource(R.string.following_none_body),
                    Modifier.absoluteOffset(460.px, 330.px),
                ) {
                    PillButton(stringResource(R.string.following_search), { topNav.navigate(SearchRoute) }, Modifier.focusRequester(focus))
                }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            }
            is FollowingState.Unreachable -> {
                val focus = remember { FocusRequester() }
                StateMessage(
                    DesignR.drawable.ic_info,
                    stringResource(R.string.following_unreachable_title),
                    stringResource(R.string.following_unreachable_body, state.retryInSec),
                    Modifier.absoluteOffset(460.px, 330.px),
                ) {
                    PillButton(stringResource(R.string.following_retry), onRetry, Modifier.focusRequester(focus))
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
            FollowingState.SignedOut -> Unit
        }
    }
}
