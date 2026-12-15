@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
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

/** Mockups "Following — nine live", "Following · loading", "Following — nobody live" and "Following — can't reach Twitch". */
@Composable
internal fun FollowingContent(state: FollowingState, lastOpened: String?, onOpen: (LiveStream, List<LiveStream>) -> Unit, onRetry: () -> Unit) {
    val topNav = LocalTopNav.current
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Row(Modifier.absoluteOffset(116.px, 80.px).height(84.px), horizontalArrangement = Arrangement.spacedBy(24.px), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.following_title), style = XtraType.display(64), color = XtraColors.Text)
            if (state is FollowingState.Live) LiveCount(state.streams.size)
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
            is FollowingState.NobodyLive -> if (state.popular.isEmpty()) {
                val focus = remember { FocusRequester() }
                StateMessage(DesignR.drawable.ic_following, stringResource(R.string.following_none_title), stringResource(R.string.following_none_body)) {
                    PillButton(stringResource(R.string.following_search), { topNav.navigate(SearchRoute) }, Modifier.focusRequester(focus), size = PillButtonSize.Large)
                }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            } else {
                PopularInstead(state.popular, lastOpened) { onOpen(it, state.popular) }
            }
            is FollowingState.Unreachable -> {
                val focus = remember { FocusRequester() }
                StateMessage(
                    DesignR.drawable.ic_info,
                    stringResource(R.string.following_unreachable_title),
                    stringResource(R.string.following_unreachable_body, state.retryInSec),
                    top = 250,
                ) {
                    PillButton(stringResource(R.string.following_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large)
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
            FollowingState.SignedOut -> Unit
        }
    }
}

/** How many are live, in a shape, and "channels live" beside it. */
@Composable
private fun LiveCount(count: Int) {
    val all = pluralStringResource(R.plurals.following_live_count, count, count)
    Row(
        Modifier.clearAndSetSemantics { contentDescription = all },
        horizontalArrangement = Arrangement.spacedBy(16.px), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(84.px).clip(MaterialShapes.Sunny.toShape()).background(AccentTones.shape), contentAlignment = Alignment.Center) {
            Text(count.toString(), style = XtraType.display(if (count < 100) 40 else 30), color = AccentTones.onShape, maxLines = 1)
        }
        Text(pluralStringResource(R.plurals.following_live_label, count), style = XtraType.body(26), color = XtraColors.Secondary, maxLines = 1)
    }
}

/** Mockup "Following — nobody live, who is popular instead": the page always has something to watch. */
@Composable
private fun PopularInstead(popular: List<LiveStream>, lastOpened: String?, onOpen: (LiveStream) -> Unit) {
    Row(Modifier.absoluteOffset(116.px, 212.px), horizontalArrangement = Arrangement.spacedBy(48.px), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(230.px).clip(MaterialShapes.Cookie12Sided.toShape()).background(AccentTones.shape), contentAlignment = Alignment.Center) {
            Icon(painterResource(DesignR.drawable.ic_following), contentDescription = null, tint = AccentTones.onShape, modifier = Modifier.size(100.px))
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.px)) {
            Text(stringResource(R.string.following_none_title), style = XtraType.display(52), color = XtraColors.Text, maxLines = 2)
            Text(stringResource(R.string.following_none_popular), style = XtraType.body(28), color = XtraColors.Secondary)
        }
    }
    Text(stringResource(R.string.following_popular), style = XtraType.display(38), color = XtraColors.Text, modifier = Modifier.absoluteOffset(116.px, 490.px))
    StreamGrid(popular, lastOpened, top = 530.px, onOpen = onOpen)
}
