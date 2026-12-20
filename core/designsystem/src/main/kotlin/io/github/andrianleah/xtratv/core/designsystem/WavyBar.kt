@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics

/** Whether a [WavyBar] draws its done part as a wave (true) or as a straight line: what tests read of its shape. */
val Waving = SemanticsPropertyKey<Boolean>("Waving")
private var SemanticsPropertyReceiver.waving by Waving

/**
 * A bar whose done part is a wave while what it measures goes on ([moving]) and a straight line when it does not
 * (docs, "Material 3 Expressive", rule 2); what is left is always straight. The wave itself stands still unless it is
 * [flowing]: over a video it would take the eye from it, and half a core of the Shield. [thumb]: an
 * upright bar between the two, with the size of `wave/thumb-*`; focus thickens the stroke and grows the thumb (`wave/thumb-focused-*`).
 */
@Composable
fun WavyBar(fraction: () -> Float, moving: Boolean, modifier: Modifier = Modifier, thumb: Boolean = false, focused: Boolean = false, flowing: Boolean = false) {
    val size = XtraTheme.size
    val colors = MaterialTheme.colorScheme
    val stroke = with(LocalDensity.current) { Stroke((if (focused) size.waveStrokeFocused else size.waveStroke).toPx(), cap = StrokeCap.Round) }
    val thumbColor = colors.onPrimaryContainer
    Box(
        modifier.semantics { waving = moving }.drawWithContent {
            drawContent()
            if (thumb) {
                val bar = if (focused) Size(size.waveThumbFocusedWidth.toPx(), size.waveThumbFocusedHeight.toPx()) else Size(size.waveThumbWidth.toPx(), size.waveThumbHeight.toPx())
                drawRoundRect(
                    thumbColor, Offset(this.size.width * fraction().coerceIn(0f, 1f) - bar.width / 2, (this.size.height - bar.height) / 2), bar,
                    CornerRadius(bar.width / 2),
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        LinearWavyProgressIndicator(
            progress = fraction,
            modifier = Modifier.fillMaxWidth().height(size.waveHeight),
            color = colors.primary,
            trackColor = XtraTheme.colors.track,
            stroke = stroke,
            trackStroke = stroke,
            gapSize = if (thumb) size.waveGapThumb else size.waveGap,
            stopSize = 0.px,
            amplitude = { if (moving) AMPLITUDE else 0f },
            wavelength = size.waveLength,
            waveSpeed = if (flowing) size.waveSpeed else 0.px,
        )
    }
}

/** How much of the wave's room it uses: a ratio of the wave's own drawing, not a length. Lower than Material's own, which was too busy under a video; a third of it was too flat (Andrian, 2026-12-15). */
private const val AMPLITUDE = 0.6f
