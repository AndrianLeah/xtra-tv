package io.github.andrianleah.xtratv.feature.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGrid
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** A category's live streams: the same grid as Following, with the category's name as the title. */
/** [onOpen]: a stream and the category's list. [lastWatched]: as in Following, the stream the player showed last. */
@Composable
fun CategoryScreen(onOpen: (LiveStream, List<LiveStream>) -> Unit, lastWatched: String? = null, viewModel: CategoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The stream opened last, so Back lands on its card, as on Following.
    var lastOpened by rememberSaveable { mutableStateOf<String?>(null) }
    CategoryContent(viewModel.title, state, lastWatched ?: lastOpened, { stream, list -> lastOpened = stream.login; onOpen(stream, list) }, viewModel::load)
}

/** The page without its view model, so tests can drive it with any state. */
@Composable
internal fun CategoryContent(title: String, state: CategoryState, lastOpened: String?, onOpen: (LiveStream, List<LiveStream>) -> Unit, onRetry: () -> Unit) {
    val space = XtraTheme.space
    ScreenScaffold(
        title = {
            Text(
                title, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(end = space.page),
            )
        },
        navigation = {},
    ) {
        when (val current = state) {
            CategoryState.Loading -> StreamGridSkeleton()
            is CategoryState.Live -> StreamGrid(current.streams, lastOpened) { onOpen(it, current.streams) }
            CategoryState.NobodyLive -> StateMessage(
                title = stringResource(R.string.category_none_title, title),
                body = "",
                modifier = Modifier.padding(top = space.stateTop),
                content = { StateIcon(DesignR.drawable.ic_search) },
            )
            CategoryState.Unreachable -> {
                val focus = remember { FocusRequester() }
                StateMessage(
                    title = stringResource(R.string.search_unreachable_title),
                    body = stringResource(R.string.search_unreachable_body),
                    modifier = Modifier.padding(top = space.stateTop),
                    content = { StateIcon(DesignR.drawable.ic_info) },
                    action = { PillButton(stringResource(R.string.search_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Large) },
                )
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            }
        }
    }
}
