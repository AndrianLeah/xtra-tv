package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.formatDuration
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.feature.player.R

/** Mockup "VOD — resume prompt": a dialog over a dimmed screen, Resume focused. */
@Composable
internal fun ResumePrompt(savedMs: Long, details: VideoDetails?, onResume: () -> Unit, onStartOver: () -> Unit) {
    val focus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f))) {
        Column(
            Modifier.absoluteOffset(520.px, 330.px).width(880.px).background(XtraColors.Toolbar, RoundedCornerShape(48.px)).padding(56.px),
            verticalArrangement = Arrangement.spacedBy(8.px),
        ) {
            Text(stringResource(R.string.vod_resume_title, formatDuration(savedMs / 1_000)), style = XtraType.display(52), color = XtraColors.Text)
            Text(
                listOfNotNull(details?.video?.title, details?.video?.lengthSeconds?.let { formatDuration(it.toLong()) }).joinToString(" · "),
                style = XtraType.body(26), color = XtraColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Row(Modifier.padding(top = 20.px), horizontalArrangement = Arrangement.spacedBy(16.px)) {
                PillButton(stringResource(R.string.vod_resume), onResume, Modifier.focusRequester(focus), unfocusedColor = XtraColors.ButtonOnSurface)
                PillButton(stringResource(R.string.vod_start_over), onStartOver, unfocusedColor = XtraColors.ButtonOnSurface)
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
