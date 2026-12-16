package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.DialogCard
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.R

/** Mockup "VOD — resume prompt": a dialog over a dimmed screen, Resume focused. */
@Composable
internal fun ResumePrompt(savedMs: Long, details: VideoDetails?, onResume: () -> Unit, onStartOver: () -> Unit) {
    val focus = remember { FocusRequester() }
    val about = listOfNotNull(details?.video?.title, details?.video?.lengthSeconds?.let { formatDuration(it.toLong()) }).joinToString(" · ")
    DialogCard(
        stringResource(R.string.vod_resume_title, formatDuration(savedMs / 1_000)),
        body = {
            Text(about, Modifier.testTag("resume-about"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        actions = {
            PillButton(stringResource(R.string.vod_resume), onResume, Modifier.focusRequester(focus))
            PillButton(stringResource(R.string.vod_start_over), onStartOver)
        },
    )
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
