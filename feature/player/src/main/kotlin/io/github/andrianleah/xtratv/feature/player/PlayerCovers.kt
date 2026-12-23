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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import io.github.andrianleah.xtratv.core.designsystem.OverlayChip
import io.github.andrianleah.xtratv.core.designsystem.PillButton
import io.github.andrianleah.xtratv.core.designsystem.PillButtonSize
import io.github.andrianleah.xtratv.core.designsystem.StateIcon
import io.github.andrianleah.xtratv.core.designsystem.StateMessage
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.ownShape
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.player.qualityLabel
import kotlinx.coroutines.delay
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

// What covers or marks the video: the ad wait, the chips over it, the points, and the end of a stream.
/** The ad is withheld: an opaque cover until a clean copy plays (mockup "Player — skipping an ad"). Never an ad frame. */
@Composable
internal fun SkippingAd(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(colors.background).testTag("ad-cover"), contentAlignment = Alignment.Center) {
        StateMessage(
            stringResource(R.string.player_skipping_title), stringResource(R.string.player_skipping_body), shape = CircleShape,
            content = {
                Box(Modifier.fillMaxSize().background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                    LoadingIndicator(color = colors.primary, modifier = Modifier.size(XtraTheme.size.loadingLarge))
                }
            },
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
    val quality = alternate.height?.let { qualityLabel(Quality(it, alternate.frameRate ?: 30f), emptyList()) }
    OverlayChip(
        if (quality != null) stringResource(R.string.player_ad_free, quality) else stringResource(R.string.player_ad_free_plain),
        modifier,
        dotColor = XtraTheme.colors.adFree,
    )
}

/** "Ad break skipped · 18 s behind" (mockup "Player — live bar: Behind after an ad break"), while [seconds] is known. */
@Composable
internal fun AdBreakChip(seconds: Int?, modifier: Modifier) {
    if (seconds == null) return
    OverlayChip(stringResource(R.string.live_ad_break_skipped, seconds), modifier, dotColor = XtraTheme.colors.adFree)
}

/** "Can’t go back to live right now", while [shown]: Back to live could not open the live stream, and the recording plays on. */
@Composable
internal fun BackToLiveFailedChip(shown: Boolean, modifier: Modifier) {
    if (shown) OverlayChip(stringResource(R.string.live_back_to_live_failed), modifier)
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
        val colors = MaterialTheme.colorScheme
        Box(Modifier.testTag("points-claimed").clearAndSetSemantics { contentDescription = all }, contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier.padding(start = XtraTheme.space.pointsInset).testTag("points-pill").height(XtraTheme.size.pointsPill)
                    .background(colors.surfaceContainerLow, CircleShape).padding(start = XtraTheme.space.pointsLabelStart, end = XtraTheme.space.pointsLabelEnd),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.points_label), style = MaterialTheme.typography.titleSmall, color = colors.onSurface, maxLines = 1)
            }
            Box(
                Modifier.testTag("points-burst").size(XtraTheme.size.shapeBurst).clip(MaterialShapes.SoftBurst.toShape()).background(colors.tertiary),
                contentAlignment = Alignment.Center,
            ) {
                Text("+$last", style = XtraTheme.type.numeral, color = colors.onTertiary, maxLines = 1)
            }
        }
    }
}

/**
 * The stream is offline, or could not be opened (mockup "Player — the stream has ended, who is still live"): on to
 * another stream of the list it came from, or back to it. [login]: whose stream ended. [raided]: the channel its raid went
 * to, after Stay here (mockup "Raid — stayed, the stream ended"): the body says so, and it comes first and focused, then
 * the next stream of the list unless that is the same channel; pressing it is [onRaided]. [onRetry]: Try again, focused,
 * for a stream that failed.
 */
@Composable
internal fun Ended(
    title: String,
    body: String,
    onLeave: () -> Unit,
    zap: ZapArrowsState = ZapArrowsState(),
    login: String? = null,
    raided: ZapEntry? = null,
    onRaided: () -> Unit = {},
    onRetry: (() -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
        StateMessage(
            title, if (raided != null) stringResource(R.string.raid_went, raided.displayName) else body,
            shape = if (login != null) ownShape(login) else MaterialShapes.Puffy.toShape(),
            content = {
                if (login != null) {
                    Text(login.take(1).uppercase(), style = XtraTheme.type.initial(XtraTheme.size.shapeState), color = XtraTheme.colors.onSurfaceMeta)
                } else {
                    StateIcon(DesignR.drawable.ic_info)
                }
            },
            action = {
                val alone = raided == null && zap.previous == null && zap.next == null
                // One button has the focus: Try again, else a stream to go to, else Back.
                val toStream = if (onRetry == null) Modifier.focusRequester(focus) else Modifier
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(XtraTheme.space.stateActions)) {
                    if (!alone) {
                        Row(horizontalArrangement = Arrangement.spacedBy(XtraTheme.space.neighbourRow)) {
                            if (raided != null) {
                                // Where the raid went takes the previous stream's place, and the focus; once, if it was next too.
                                RaidedNeighbour(raided, onRaided, toStream)
                                zap.next?.takeIf { it.login != raided.login }?.let { Neighbour(it, ZapDirection.Next, zap.onZap) }
                            } else {
                                // The next one first in line for the focus, as the list goes on.
                                zap.previous?.let { Neighbour(it, ZapDirection.Previous, zap.onZap, if (zap.next == null) toStream else Modifier) }
                                zap.next?.let { Neighbour(it, ZapDirection.Next, zap.onZap, toStream) }
                            }
                        }
                    }
                    if (onRetry != null) {
                        PillButton(stringResource(DesignR.string.designsystem_more_retry), onRetry, Modifier.focusRequester(focus), size = PillButtonSize.Regular)
                    }
                    PillButton(
                        stringResource(R.string.vod_back), onLeave, if (alone) toStream else Modifier,
                        size = if (alone && onRetry == null) PillButtonSize.Large else PillButtonSize.Regular,
                    )
                }
            },
        )
    }
    // Where the raid went may be known a moment after the end: it takes the focus then.
    LaunchedEffect(raided != null) { focus.requestFocus() }
}
