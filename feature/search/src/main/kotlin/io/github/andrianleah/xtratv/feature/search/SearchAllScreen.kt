package io.github.andrianleah.xtratv.feature.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CardGrid
import io.github.andrianleah.xtratv.core.designsystem.CardGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.CategoryGrid
import io.github.andrianleah.xtratv.core.designsystem.CategoryGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.PagedContent
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.TileGrid
import io.github.andrianleah.xtratv.core.designsystem.TileGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.channelKey
import io.github.andrianleah.xtratv.core.designsystem.videoKey
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** Search's Show all: one group of what was searched, on a page of its own whose grid keeps loading. */
@Composable
fun SearchAllScreen(
    onChannel: (login: String) -> Unit,
    onCategory: (Category) -> Unit,
    onVideo: (Video) -> Unit,
    viewModel: SearchAllViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SearchAllContent(
        query = viewModel.query,
        state = state,
        lastOpened = viewModel.lastOpened,
        onChannel = { viewModel.opened(channelKey(it)); onChannel(it) },
        onCategory = { viewModel.opened(it.name); onCategory(it) },
        onVideo = { viewModel.opened(videoKey(it.id)); onVideo(it) },
        onMore = viewModel::more,
        onRetryMore = viewModel::retryMore,
        onRetry = viewModel::retry,
    )
}

/**
 * Mockups "Search — Show all: channels for “minecraft”" and "… videos for “minecraft”, the next ones loading below": no
 * top bar; the group's name for the title with “[query]” beside it; then the group's grid, `grid-top` under content-top,
 * as Search's rows show it: channel tiles seven a row, box art, video cards with the channel's name. [lastOpened] is the
 * grid's key of the item to focus (`channel-<login>`, a category's name, `video-<id>`). [onMore] asks for the next page,
 * [onRetryMore] again for one that failed, [onRetry] for a first page that failed.
 */
@Composable
internal fun SearchAllContent(
    query: String,
    state: SearchAllState,
    lastOpened: String?,
    onChannel: (login: String) -> Unit,
    onCategory: (Category) -> Unit,
    onVideo: (Video) -> Unit,
    onMore: () -> Unit,
    onRetryMore: () -> Unit,
    onRetry: () -> Unit,
) {
    val space = XtraTheme.space
    ScreenScaffold(
        title = { Title(state.group, query) },
        navigation = {},
    ) {
        val top = space.gridTop
        when (state.group) {
            SearchGroup.Channels -> GroupGrid(state.channels, query, onRetry, loading = { TileGridSkeleton(top) }) { channels, more ->
                TileGrid(
                    channels, key = { channelKey(it.login) }, focusKey = lastOpened, takeFocus = true, top = top,
                    more = more, onMore = onMore, moreFailed = stringResource(R.string.search_more_failed_channels), onRetryMore = onRetryMore,
                ) { channel, modifier -> FoundChannel(channel, { onChannel(channel.login) }, modifier) }
            }
            SearchGroup.Categories -> GroupGrid(state.categories, query, onRetry, loading = { CategoryGridSkeleton(top) }) { categories, more ->
                CategoryGrid(
                    categories, lastOpened, onCategory, top = top,
                    more = more, onMore = onMore, moreFailed = stringResource(R.string.search_more_failed_categories), onRetryMore = onRetryMore,
                )
            }
            SearchGroup.Videos -> GroupGrid(state.videos, query, onRetry, loading = { CardGridSkeleton(top) }) { videos, more ->
                val now = remember { Instant.now() }
                CardGrid(
                    videos, key = { videoKey(it.id) }, focusKey = lastOpened, takeFocus = true, top = top,
                    more = more, onMore = onMore, moreFailed = stringResource(R.string.search_more_failed_videos), onRetryMore = onRetryMore,
                ) { video, modifier -> FoundVideo(video, now, { onVideo(video) }, modifier) }
            }
        }
    }
}

/** The group's name as a page's title, and “[query]” beside it, `title-count` apart as Following's count; a long query is cut. */
@Composable
private fun Title(group: SearchGroup, query: String) {
    val space = XtraTheme.space
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(end = space.page),
        horizontalArrangement = Arrangement.spacedBy(space.titleCount),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(group.label), style = MaterialTheme.typography.displayMedium, color = colors.onSurface, maxLines = 1)
        Text(
            stringResource(R.string.search_all_query, query), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** The group's list: the grid's placeholders while its first page loads, then the grid, or a message. */
@Composable
private fun <T> GroupGrid(
    state: Paged<T>,
    query: String,
    onRetry: () -> Unit,
    loading: @Composable () -> Unit,
    ready: @Composable (List<T>, More) -> Unit,
) {
    PagedContent(
        state,
        loading = loading,
        empty = { Message(stringResource(R.string.search_no_results, query), DesignR.drawable.ic_search) },
        unreachable = {
            Message(
                stringResource(R.string.search_unreachable_title), DesignR.drawable.ic_info,
                body = stringResource(R.string.search_unreachable_body), action = stringResource(R.string.search_retry), onAction = onRetry,
            )
        },
        ready = ready,
    )
}

/** A message `state-top` under content-top, nothing being above it; its [action], if any, takes the focus. */
@Composable
private fun Message(title: String, @DrawableRes icon: Int, body: String = "", action: String? = null, onAction: () -> Unit = {}) {
    FocusedMessage(
        title = title, icon = icon, top = XtraTheme.space.stateTop, body = body,
        action = action, onAction = onAction, actionSize = PillButtonSize.Regular,
    )
}
