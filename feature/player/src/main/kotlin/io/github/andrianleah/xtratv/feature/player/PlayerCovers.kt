package io.github.andrianleah.xtratv.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.andrianleah.xtratv.core.designsystem.OverlayChip
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.designsystem.XtraColors
import io.github.andrianleah.xtratv.core.designsystem.XtraType
import io.github.andrianleah.xtratv.core.designsystem.focusTones
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.player.AdState
import kotlinx.coroutines.delay

// What covers or marks the video: the ad wait, the ad-free chip, and the end of a stream.
/** The ad is withheld: an opaque cover until a clean copy plays (mockup "Player · skipping an ad"). Never an ad frame. */
@Composable
internal fun SkippingAd() {
    val purple = focusTones(XtraColors.TwitchPurple)
    Column(
        Modifier.fillMaxSize().background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.px, Alignment.CenterVertically),
    ) {
        Icon(painterResource(DesignR.drawable.ic_logo), contentDescription = null, tint = purple.shape, modifier = Modifier.size(72.px))
        Text(stringResource(R.string.player_skipping_title), style = XtraType.display(48), color = XtraColors.Text)
        Text(stringResource(R.string.player_skipping_body), style = XtraType.body(26), color = XtraColors.Secondary, textAlign = TextAlign.Center)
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

/** "+50 channel points" (mockup "Player — bonus claimed chip"), while a bonus just claimed is known. */
@Composable
internal fun PointsChip(points: Int?, modifier: Modifier) {
    if (points == null) return
    OverlayChip(stringResource(R.string.points_claimed, points), modifier, dotColor = focusTones(XtraColors.TwitchPurple).shape)
}

/** The stream is offline, or could not be opened (mockup "Player — stream ended, arrows"): back to the list, or on to another of it. */
@Composable
internal fun Ended(title: String, body: String, onLeave: () -> Unit, zap: ZapArrowsState = ZapArrowsState()) {
    val focus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.px, Alignment.CenterVertically),
        ) {
            Text(title, style = XtraType.display(48), color = XtraColors.Text)
            Text(body, style = XtraType.body(26), color = XtraColors.Secondary)
            PillButton(stringResource(R.string.vod_back), onLeave, Modifier.focusRequester(focus))
        }
        ZapArrows(zap, left = 116, right = 1920 - 116)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}
