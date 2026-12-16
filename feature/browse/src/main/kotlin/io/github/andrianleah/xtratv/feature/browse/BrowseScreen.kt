package io.github.andrianleah.xtratv.feature.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CategoryGrid
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.Tabs
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.navigation.BrowseRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** [onStream]: a live stream and the list it was opened from. [lastWatched]: as in Following, the stream the player showed last. */
@Composable
fun BrowseScreen(
    onStream: (LiveStream, List<LiveStream>) -> Unit,
    onCategory: (Category) -> Unit,
    lastWatched: String? = null,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BrowseContent(
        state = state,
        lastStream = lastWatched ?: viewModel.lastStream,
        lastCategory = viewModel.lastCategory,
        onTab = viewModel::select,
        onStream = { stream, list -> viewModel.openedStream(stream.login); onStream(stream, list) },
        onCategory = { viewModel.openedCategory(it.name); onCategory(it) },
        onRetry = viewModel::retry,
    )
}

/** Mockups "Browse — live channels" and "Browse — categories". */
@Composable
internal fun BrowseContent(
    state: BrowseState,
    lastStream: String?,
    lastCategory: String?,
    onTab: (BrowseTab) -> Unit,
    onStream: (LiveStream, List<LiveStream>) -> Unit,
    onCategory: (Category) -> Unit,
    onRetry: () -> Unit,
) {
    val topNav = LocalTopNav.current
    val space = XtraTheme.space
    ScreenScaffold(
        // The tabs sit above content-top, under the title: they are part of the title's block.
        title = {
            Column {
                Text(stringResource(R.string.browse_title), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(space.titleTabs))
                Tabs(
                    labels = listOf(stringResource(R.string.browse_live), stringResource(R.string.browse_categories)),
                    selected = state.tab.ordinal,
                    onSelect = { onTab(BrowseTab.entries[it]) },
                )
            }
        },
        navigation = {
            if (topNav.items.isNotEmpty()) {
                TopNavigation(topNav.items, BrowseRoute, { topNav.navigate(it.route) }, person = topNav.person, onPerson = topNav.onPerson)
            }
        },
    ) {
        when (state.tab) {
            BrowseTab.Live -> TabContent(state.live, onRetry) { StreamGrid(it, lastStream, top = space.gridTabs) { stream -> onStream(stream, it) } }
            BrowseTab.Categories -> TabContent(state.categories, onRetry) { CategoryGrid(it, lastCategory, onCategory, top = space.gridTabs) }
        }
    }
}

@Composable
private fun <T> TabContent(state: TabState<T>, onRetry: () -> Unit, ready: @Composable (List<T>) -> Unit) {
    val message = Modifier.padding(top = XtraTheme.space.stateTabs)
    when (state) {
        TabState.Loading -> StreamGridSkeleton(top = XtraTheme.space.gridTabs)
        is TabState.Ready -> ready(state.items)
        TabState.Empty -> StateMessage(title = stringResource(R.string.browse_empty), body = "", modifier = message, content = { StateIcon(DesignR.drawable.ic_browse) })
        TabState.Unreachable -> {
            val focus = remember { FocusRequester() }
            StateMessage(
                title = stringResource(R.string.browse_unreachable_title),
                body = stringResource(R.string.browse_unreachable_body),
                modifier = message,
                content = { StateIcon(DesignR.drawable.ic_info) },
                action = { PillButton(stringResource(R.string.browse_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
            )
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        }
    }
}
