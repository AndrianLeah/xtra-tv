package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ageText
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoType
import java.time.Instant
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * The Videos tab (mockup "Following — Videos tab, first video focused"): the latest videos of the channels most recently
 * live, in the channel page's grid of cards. [lastVideo]: the video opened last, focused on return. Empty, the tabs keep the focus.
 */
@Composable
internal fun VideosTab(
    state: TabState<Video>,
    colors: Map<String, String?>,
    watched: Map<String, Float>,
    lastVideo: String?,
    onVideo: (Video) -> Unit,
    onRetry: () -> Unit,
) {
    when (state) {
        TabState.Loading -> StreamGridSkeleton(top = XtraTheme.space.gridTabs)
        is TabState.Ready -> Videos(state.items, colors, watched, lastVideo, onVideo)
        TabState.Empty -> StateMessage(
            title = stringResource(R.string.following_videos_none_title),
            body = stringResource(R.string.following_videos_none_body),
            modifier = Modifier.padding(top = XtraTheme.space.stateTabs),
            content = { StateIcon(DesignR.drawable.ic_video) },
        )
        is TabState.Unreachable -> Unreachable(state.retryInSec, onRetry)
    }
}

/**
 * 4 columns of cards, `grid-column` apart across and `video-row` down, the first row under the tabs; the focus goes once
 * to [focusId]'s card (else the first) when the grid appears. When the list changes, a card with the focus that left gives
 * it to the one now in its place, and a reload while no card has the focus shows the list from its start.
 */
@Composable
private fun Videos(videos: List<Video>, colors: Map<String, String?>, watched: Map<String, Float>, focusId: String?, onVideo: (Video) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    val space = XtraTheme.space
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    val focused = remember { FocusedCard() }
    val shown = remember { ShownVideos(videos) }
    var target by remember { mutableStateOf(focusId?.takeIf { id -> videos.any { it.id == id } } ?: videos.first().id) }
    // Read while composing, before the card that leaves gives up the focus.
    val lost = remember(videos) { focused.id?.takeIf { id -> videos.none { it.id == id } } != null }
    LaunchedEffect(Unit) {
        grid.scrollToItem(videos.indexOfFirst { it.id == target }.coerceAtLeast(0))
        withFrameNanos { }
        focus.requestFocus()
    }
    LaunchedEffect(videos) {
        if (videos == shown.videos) return@LaunchedEffect
        shown.videos = videos
        if (lost) {
            target = videos[focused.index.coerceAtMost(videos.lastIndex)].id
            withFrameNanos { }
            focus.requestFocus()
        } else if (focused.id == null) {
            grid.scrollToItem(0)
        }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = grid,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.videoRow),
        modifier = Modifier
            .fillMaxSize()
            .padding(top = space.gridTabs - space.gridTop)
            .onFocusChanged { if (!it.hasFocus) focused.id = null },
    ) {
        itemsIndexed(videos, key = { _, video -> video.id }) { index, video ->
            val views = formatViewers(video.views, locale)
            VideoCard(
                title = video.title,
                meta = when (video.type) {
                    VideoType.Archive -> stringResource(R.string.following_video_meta, video.channelName, views)
                    VideoType.Highlight -> stringResource(R.string.following_video_meta_type, video.channelName, stringResource(R.string.following_video_highlight), views)
                    VideoType.Upload -> stringResource(R.string.following_video_meta_type, video.channelName, stringResource(R.string.following_video_upload), views)
                },
                previewUrl = video.previewUrl,
                duration = formatDuration(video.lengthSeconds.toLong()),
                age = ageText(video.createdAt, now),
                watched = watched[video.id],
                brandHex = colors[video.channelLogin],
                onClick = { onVideo(video) },
                modifier = Modifier
                    .testTag("video-${video.id}")
                    .then(if (video.id == target) Modifier.focusRequester(focus) else Modifier)
                    .onFocusChanged {
                        if (it.isFocused) {
                            focused.id = video.id
                            focused.index = index
                        }
                    },
            )
        }
    }
}

/** Which card has the focus, kept out of the composition's state: it only decides where the focus goes next. */
private class FocusedCard {
    var id: String? = null
    var index = 0
}

/** The list the grid showed last, to tell a change from the first time. */
private class ShownVideos(var videos: List<Video>)
