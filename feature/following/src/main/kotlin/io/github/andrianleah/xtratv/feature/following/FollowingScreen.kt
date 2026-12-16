@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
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
    val space = XtraTheme.space
    ScreenScaffold(
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(space.titleCount), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.following_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                if (state is FollowingState.Live) LiveCount(state.streams.size)
            }
        },
        navigation = {
            if (topNav.items.isNotEmpty()) {
                TopNavigation(topNav.items, FollowingRoute, { topNav.navigate(it.route) }, person = topNav.person, onPerson = topNav.onPerson)
            }
        },
    ) {
        when (state) {
            FollowingState.Loading -> StreamGridSkeleton()
            is FollowingState.Live -> StreamGrid(state.streams, lastOpened) { onOpen(it, state.streams) }
            is FollowingState.NobodyLive -> if (state.popular.isEmpty()) {
                val focus = remember { FocusRequester() }
                StateMessage(
                    title = stringResource(R.string.following_none_title),
                    body = stringResource(R.string.following_none_body),
                    modifier = Modifier.padding(top = space.stateTop),
                    content = { StateIcon(DesignR.drawable.ic_following) },
                    action = { PillButton(stringResource(R.string.following_search), { topNav.navigate(SearchRoute) }, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
                )
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            } else {
                PopularInstead(state.popular, lastOpened) { onOpen(it, state.popular) }
            }
            is FollowingState.Unreachable -> {
                val focus = remember { FocusRequester() }
                StateMessage(
                    title = stringResource(R.string.following_unreachable_title),
                    body = stringResource(R.string.following_unreachable_body, state.retryInSec),
                    modifier = Modifier.padding(top = space.stateTop),
                    content = { StateIcon(DesignR.drawable.ic_info) },
                    action = { PillButton(stringResource(R.string.following_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
                )
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
            FollowingState.SignedOut -> Unit
        }
    }
}

/**
 * How many are live, in a shape, and "channels live" beside it. It is as high as the title beside it and takes no height
 * of its own, so the title stays where the other pages' titles are whether the count shows or not.
 */
@Composable
private fun LiveCount(count: Int) {
    val all = pluralStringResource(R.plurals.following_live_count, count, count)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, 0) { placeable.place(0, -placeable.height / 2) }
            }
            .clearAndSetSemantics { contentDescription = all },
        horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.iconLabel), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(XtraTheme.size.shapeCount).clip(MaterialShapes.Sunny.toShape()).background(colors.primary), contentAlignment = Alignment.Center) {
            // Three digits do not fit the numeral's 44 px in the shape: they take the next role down.
            Text(count.toString(), style = if (count < 100) XtraTheme.type.numeral else MaterialTheme.typography.headlineSmall, color = colors.onPrimary, maxLines = 1)
        }
        Text(pluralStringResource(R.plurals.following_live_label, count), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1)
    }
}

/** Mockup "Following — nobody live, who is popular instead": the page always has something to watch. */
@Composable
private fun PopularInstead(popular: List<LiveStream>, lastOpened: String?, onOpen: (LiveStream) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val space = XtraTheme.space
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = space.page)) {
            // The shape stands above content-top and the text block above the shape's centre, as the file draws them.
            Row(
                Modifier.offset(y = -space.popularShapeLift),
                horizontalArrangement = Arrangement.spacedBy(space.stateActions), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.testTag("popular-shape").size(XtraTheme.size.shapeState).clip(MaterialShapes.Cookie12Sided.toShape()).background(colors.primary), contentAlignment = Alignment.Center) {
                    Icon(painterResource(DesignR.drawable.ic_following), contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(XtraTheme.size.iconState))
                }
                Column(Modifier.offset(y = -space.popularTextLift), verticalArrangement = Arrangement.spacedBy(space.stateBody)) {
                    Text(stringResource(R.string.following_none_title), style = MaterialTheme.typography.displaySmall, color = colors.onSurface, maxLines = 2)
                    Text(stringResource(R.string.following_none_popular), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                }
            }
            Text(
                stringResource(R.string.following_popular), style = MaterialTheme.typography.headlineSmall, color = colors.onSurface,
                modifier = Modifier.padding(top = space.stateActions),
            )
        }
        Box(Modifier.weight(1f)) { StreamGrid(popular, lastOpened, top = space.stateActions, onOpen = onOpen) }
    }
}
