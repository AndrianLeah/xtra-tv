package io.github.andrianleah.xtratv.feature.search

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrianleah.xtratv.core.designsystem.CardGrid
import io.github.andrianleah.xtratv.core.designsystem.CardGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.CategoryGrid
import io.github.andrianleah.xtratv.core.designsystem.CategoryGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.ChannelTile
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.ScreenScaffold
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.TileGrid
import io.github.andrianleah.xtratv.core.designsystem.TileGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.SearchGroup
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.twitch.Paged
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
                val locale = LocalConfiguration.current.locales[0]
                TileGrid(
                    channels, key = { channelKey(it.login) }, focusKey = lastOpened, takeFocus = true, top = top,
                    more = more, onMore = onMore, moreFailed = stringResource(R.string.search_more_failed_channels), onRetryMore = onRetryMore,
                ) { channel, modifier ->
                    val viewers = channel.viewers
                    ChannelTile(
                        channel.displayName, channel.avatarUrl, channel.colorHex, channel.login,
                        if (viewers != null) stringResource(R.string.search_live, formatViewers(viewers, locale)) else stringResource(R.string.search_offline),
                        live = viewers != null, onClick = { onChannel(channel.login) }, modifier = modifier,
                    )
                }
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
                ) { video, modifier ->
                    // As in Search's Videos row: the channel's name, the length and the age, no watched bar.
                    VideoCard(
                        title = video.title,
                        meta = video.channelName,
                        previewUrl = video.previewUrl,
                        duration = formatDuration(video.lengthSeconds.toLong()),
                        age = ageText(video.createdAt, now),
                        watched = null,
                        brandHex = null,
                        onClick = { onVideo(video) },
                        modifier = modifier,
                    )
                }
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
    when (state) {
        Paged.Loading -> loading()
        is Paged.Ready -> ready(state.items, state.more)
        Paged.Empty -> Message(stringResource(R.string.search_no_results, query), DesignR.drawable.ic_search)
        Paged.Unreachable -> Message(
            stringResource(R.string.search_unreachable_title), DesignR.drawable.ic_info,
            body = stringResource(R.string.search_unreachable_body), action = stringResource(R.string.search_retry), onAction = onRetry,
        )
    }
}

/** A message `state-top` under content-top, nothing being above it; its [action], if any, takes the focus. */
@Composable
private fun Message(title: String, @DrawableRes icon: Int, body: String = "", action: String? = null, onAction: () -> Unit = {}) {
    val focus = remember { FocusRequester() }
    StateMessage(
        title = title,
        body = body,
        modifier = Modifier.padding(top = XtraTheme.space.stateTop),
        content = { StateIcon(icon) },
        action = action?.let { text -> @Composable { PillButton(text, onAction, Modifier.focusRequester(focus)) } },
    )
    if (action != null) LaunchedEffect(Unit) { focus.requestFocus() }
}
