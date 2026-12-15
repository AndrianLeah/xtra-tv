@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import io.github.andrianleah.xtratv.core.designsystem.AccentTones
import io.github.andrianleah.xtratv.core.designsystem.HighlightTones
import io.github.andrianleah.xtratv.core.designsystem.OverlayChip
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.ownShape
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.player.AdState
import kotlinx.coroutines.delay

// What covers or marks the video: the ad wait, the ad-free chip, and the end of a stream.
/** The ad is withheld: an opaque cover until a clean copy plays (mockup "Player — skipping an ad"). Never an ad frame. */
@Composable
internal fun SkippingAd() {
    Column(Modifier.fillMaxSize().background(Color.Black), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(240.px).background(AccentTones.container, CircleShape), contentAlignment = Alignment.Center) {
            LoadingIndicator(color = AccentTones.shape, modifier = Modifier.size(190.px))
        }
        Text(stringResource(R.string.player_skipping_title), style = XtraType.display(60), color = XtraColors.Text, modifier = Modifier.padding(top = 44.px))
        Text(
            stringResource(R.string.player_skipping_body), style = XtraType.body(26), color = XtraColors.Secondary, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.px),
        )
    }
}

/** "Ad skipped · ad-free copy, 720p60": with the controls, and for 5 seconds after the source changes. */
@Composable
internal fun AdFreeChip(ad: AdState, controlsVisible: Boolean, modifier: Modifier) {
    val alternate = ad as? AdState.AlternateSource
    var recent by remember { mutableStateOf(false) }
    LaunchedEffect(alternate?.playerType, alternate?.height) {
        recent = alternate != null
        delay(5_000)
        recent = false
    }
    if (alternate == null || !(controlsVisible || recent)) return
    val quality = alternate.height?.let { h -> "${h}p" + (alternate.frameRate?.takeIf { it >= 50f }?.let { "%.0f".format(it) } ?: "") }
    OverlayChip(
        if (quality != null) stringResource(R.string.player_ad_free, quality) else stringResource(R.string.player_ad_free_plain),
        modifier,
        dotColor = XtraColors.AdFreeDot,
    )
}

/** "Ad break skipped · 18 s behind" (mockup "Player — live bar: Behind after an ad break"), while [seconds] is known. */
@Composable
internal fun AdBreakChip(seconds: Int?, modifier: Modifier) {
    if (seconds == null) return
    OverlayChip(stringResource(R.string.live_ad_break_skipped, seconds), modifier, dotColor = XtraColors.AdFreeDot)
}

/**
 * "+50" in a magenta burst that springs in, "Channel points" beside it (mockup "Player — a poll in the chat, points
 * claimed"), while a bonus just claimed is known. The one place with this colour.
 */
@Composable
internal fun PointsClaimed(points: Int?, modifier: Modifier) {
    var last by remember { mutableIntStateOf(0) }
    if (points != null) last = points
    AnimatedVisibility(
        points != null, modifier,
        enter = scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.4f, transformOrigin = TransformOrigin(0f, 0.5f)) + fadeIn(),
        exit = fadeOut(),
    ) {
        val all = stringResource(R.string.points_claimed, last)
        Box(Modifier.testTag("points-claimed").clearAndSetSemantics { contentDescription = all }, contentAlignment = Alignment.CenterStart) {
            Box(Modifier.padding(start = 70.px).height(84.px).background(XtraColors.Toolbar, CircleShape).padding(start = 90.px, end = 36.px), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.points_label), style = XtraType.label(26), color = XtraColors.Text, maxLines = 1)
            }
            Box(Modifier.size(148.px).clip(MaterialShapes.SoftBurst.toShape()).background(HighlightTones.shape), contentAlignment = Alignment.Center) {
                Text("+$last", style = XtraType.display(if (last < 100) 44 else 36), color = HighlightTones.onShape, maxLines = 1)
            }
        }
    }
}

/**
 * The stream is offline, or could not be opened (mockup "Player — the stream has ended, who is still live"): on to
 * another stream of the list it came from, or back to it. [login]: whose stream ended.
 */
@Composable
internal fun Ended(title: String, body: String, onLeave: () -> Unit, zap: ZapArrowsState = ZapArrowsState(), login: String? = null) {
    val focus = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().background(Color.Black), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.size(220.px).clip(if (login != null) ownShape(login) else MaterialShapes.Puffy.toShape()).background(XtraColors.ButtonOnSurface),
            contentAlignment = Alignment.Center,
        ) {
            if (login != null) {
                Text(login.take(1).uppercase(), style = XtraType.display(100), color = XtraColors.Meta)
            } else {
                Icon(painterResource(DesignR.drawable.ic_info), contentDescription = null, tint = XtraColors.Meta, modifier = Modifier.size(92.px))
            }
        }
        Text(title, style = XtraType.display(60), color = XtraColors.Text, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 40.px))
        Text(body, style = XtraType.body(28), color = XtraColors.Secondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.px))
        if (zap.previous != null || zap.next != null) {
            Row(Modifier.padding(top = 48.px), horizontalArrangement = Arrangement.spacedBy(40.px)) {
                // The next one first in line for the focus, as the list goes on.
                zap.previous?.let { Neighbour(it, ZapDirection.Previous, zap.onZap, if (zap.next == null) Modifier.focusRequester(focus) else Modifier) }
                zap.next?.let { Neighbour(it, ZapDirection.Next, zap.onZap, Modifier.focusRequester(focus)) }
            }
        }
        val alone = zap.previous == null && zap.next == null
        PillButton(
            stringResource(R.string.vod_back), onLeave, Modifier.padding(top = 44.px).then(if (alone) Modifier.focusRequester(focus) else Modifier),
            unfocusedColor = XtraColors.ButtonOnSurface, size = if (alone) PillButtonSize.Large else PillButtonSize.Regular,
        )
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
