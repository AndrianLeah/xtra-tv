package io.github.andrianleah.xtratv.feature.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CategoryGrid
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.Tabs
import io.github.andrianleah.xtratv.core.designsystem.TopNavigation
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.px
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
    Box(Modifier.fillMaxSize().background(XtraColors.Background)) {
        Text(stringResource(R.string.browse_title), style = XtraType.display(64), color = XtraColors.Text, modifier = Modifier.absoluteOffset(116.px, 84.px))
        if (topNav.items.isNotEmpty()) {
            TopNavigation(
                items = topNav.items, selected = BrowseRoute, onSelect = { topNav.navigate(it.route) },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 92.px, end = 113.px),
                person = topNav.person, onPerson = topNav.onPerson,
            )
        }
        Tabs(
            labels = listOf(stringResource(R.string.browse_live), stringResource(R.string.browse_categories)),
            selected = state.tab.ordinal,
            onSelect = { onTab(BrowseTab.entries[it]) },
            modifier = Modifier.absoluteOffset(116.px, 180.px),
        )
        when (state.tab) {
            BrowseTab.Live -> TabContent(state.live, onRetry) { StreamGrid(it, lastStream, top = GRID_TOP - 40.px) { stream -> onStream(stream, it) } }
            BrowseTab.Categories -> TabContent(state.categories, onRetry) { CategoryGrid(it, lastCategory, onCategory, top = GRID_TOP) }
        }
    }
}

/** The grid starts at y 300 in both mockups (the stream grid adds its own 40 px above the first row). */
private val GRID_TOP = 300.px

@Composable
private fun <T> TabContent(state: TabState<T>, onRetry: () -> Unit, ready: @Composable (List<T>) -> Unit) {
    when (state) {
        TabState.Loading -> StreamGridSkeleton(top = GRID_TOP - 40.px)
        is TabState.Ready -> ready(state.items)
        TabState.Empty -> StateMessage(DesignR.drawable.ic_browse, stringResource(R.string.browse_empty), "", top = 280)
        TabState.Unreachable -> {
            val focus = remember { FocusRequester() }
            StateMessage(
                DesignR.drawable.ic_info,
                stringResource(R.string.browse_unreachable_title),
                stringResource(R.string.browse_unreachable_body),
                top = 280,
            ) {
                PillButton(stringResource(R.string.browse_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large)
            }
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        }
    }
}
