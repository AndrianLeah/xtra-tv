package io.github.andrianleah.xtratv.feature.following

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
 * live, in the channel page's grid of cards. [lastVideo]: the video opened last, focused on return. Empty, [tabFocus] (the
 * Videos tab) takes the focus.
 */
@Composable
internal fun VideosTab(
    state: TabState<Video>,
    colors: Map<String, String?>,
    watched: Map<String, Float>,
    lastVideo: String?,
    onVideo: (Video) -> Unit,
    onRetry: () -> Unit,
    tabFocus: FocusRequester,
) {
    when (state) {
        TabState.Loading -> StreamGridSkeleton(top = XtraTheme.space.gridTabs)
        is TabState.Ready -> Videos(state.items, colors, watched, lastVideo, onVideo)
        TabState.Empty -> {
            StateMessage(
                title = stringResource(R.string.following_videos_none_title),
                body = stringResource(R.string.following_videos_none_body),
                modifier = Modifier.padding(top = XtraTheme.space.stateTabs),
                content = { StateIcon(DesignR.drawable.ic_video) },
            )
            // Nothing to focus below: the focus goes to the Videos tab, so Right still reaches the others.
            LaunchedEffect(Unit) { tabFocus.requestFocus() }
        }
        is TabState.Unreachable -> Unreachable(state.retryInSec, onRetry)
    }
}

/** 4 columns of cards, `grid-column` apart across and `video-row` down, the first row under the tabs. */
@Composable
private fun Videos(videos: List<Video>, colors: Map<String, String?>, watched: Map<String, Float>, focusId: String?, onVideo: (Video) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    val space = XtraTheme.space
    val focus = rememberGridFocus(videos, { it.id }, focusId, reset = Unit, takeFocus = true)
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = focus.state,
        contentPadding = PaddingValues(start = space.page, end = space.page, top = space.gridTop, bottom = space.gridBottom),
        horizontalArrangement = Arrangement.spacedBy(space.gridColumn),
        verticalArrangement = Arrangement.spacedBy(space.videoRow),
        modifier = focus.container.fillMaxSize().padding(top = space.gridTabs - space.gridTop),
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
                modifier = Modifier.testTag("video-${video.id}").then(focus.item(video.id, index)),
            )
        }
    }
}
