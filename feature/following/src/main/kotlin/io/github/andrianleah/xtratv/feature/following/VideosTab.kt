package io.github.andrianleah.xtratv.feature.following

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.andrianleah.xtratv.core.designsystem.CardGrid
import io.github.andrianleah.xtratv.core.designsystem.FocusedMessage
import io.github.andrianleah.xtratv.core.designsystem.PagedContent
import io.github.andrianleah.xtratv.core.designsystem.StreamGridSkeleton
import io.github.andrianleah.xtratv.core.designsystem.VideoCard
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.formatViewers
import io.github.andrianleah.xtratv.core.designsystem.videoKey
import io.github.andrianleah.xtratv.core.model.Paged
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
    state: Paged<Video>,
    colors: Map<String, String?>,
    watched: Map<String, Float>,
    lastVideo: String?,
    onVideo: (Video) -> Unit,
    onRetry: () -> Unit,
    tabFocus: FocusRequester,
) {
    PagedContent(
        state,
        loading = { StreamGridSkeleton(top = XtraTheme.space.gridTabs) },
        empty = {
            // Nothing to focus below: the focus goes to the Videos tab, so Right still reaches the others.
            FocusedMessage(
                title = stringResource(R.string.following_videos_none_title), icon = DesignR.drawable.ic_video, top = XtraTheme.space.stateTabs,
                body = stringResource(R.string.following_videos_none_body), fallbackFocus = tabFocus,
            )
        },
        unreachable = { Unreachable(onRetry) },
    ) { videos, _ -> Videos(videos, colors, watched, lastVideo, onVideo) }
}

/**
 * The channel page's grid of cards, the first row under the tabs. [lastVideo]'s card has the focus on return; a reload
 * while no card has the focus shows the list from its first card (the videos have no order to change: the reset key
 * stays the same).
 */
@Composable
private fun Videos(videos: List<Video>, colors: Map<String, String?>, watched: Map<String, Float>, lastVideo: String?, onVideo: (Video) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val now = remember { Instant.now() }
    CardGrid(videos, key = { videoKey(it.id) }, focusKey = lastVideo?.let(::videoKey), takeFocus = true, top = XtraTheme.space.gridTabs, resetKey = Unit) { video, modifier ->
        val views = formatViewers(video.views, locale)
        VideoCard(
            video = video,
            meta = when (video.type) {
                VideoType.Archive -> stringResource(R.string.following_video_meta, video.channelName, views)
                VideoType.Highlight -> stringResource(R.string.following_video_meta_type, video.channelName, stringResource(R.string.following_video_highlight), views)
                VideoType.Upload -> stringResource(R.string.following_video_meta_type, video.channelName, stringResource(R.string.following_video_upload), views)
            },
            now = now,
            onClick = { onVideo(video) },
            modifier = modifier,
            watched = watched[video.id],
            brandHex = colors[video.channelLogin],
        )
    }
}
