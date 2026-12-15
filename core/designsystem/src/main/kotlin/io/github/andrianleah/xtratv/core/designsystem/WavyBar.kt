@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity

/**
 * A bar whose done part is a wave while what it measures goes on ([moving]) and a straight line when it does not
 * (docs, "Material 3 Expressive", rule 2); what is left is always straight. The wave itself stands still unless it is
 * [flowing]: over a video it would take the eye from it, and half a core of the Shield. [thumb]: an
 * upright bar between the two, larger with focus.
 */
@Composable
fun WavyBar(fraction: () -> Float, moving: Boolean, modifier: Modifier = Modifier, thumb: Boolean = false, focused: Boolean = false, flowing: Boolean = false) {
    val stroke = with(LocalDensity.current) { Stroke((if (focused) 10.px else 8.px).toPx(), cap = StrokeCap.Round) }
    Box(
        modifier.drawWithContent {
            drawContent()
            if (thumb) {
                val bar = Size((if (focused) 14.px else 8.px).toPx(), (if (focused) 48.px else 40.px).toPx())
                drawRoundRect(
                    AccentTones.text, Offset(size.width * fraction().coerceIn(0f, 1f) - bar.width / 2, (size.height - bar.height) / 2), bar,
                    CornerRadius(bar.width / 2),
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        LinearWavyProgressIndicator(
            progress = fraction,
            modifier = Modifier.fillMaxWidth().height(26.px),
            color = AccentTones.shape,
            trackColor = Color.White.copy(alpha = 0.25f),
            stroke = stroke,
            trackStroke = stroke,
            gapSize = if (thumb) 22.px else 14.px,
            stopSize = 0.px,
            amplitude = { if (moving) AMPLITUDE else 0f },
            wavelength = 80.px,
            waveSpeed = if (flowing) 32.px else 0.px,
        )
    }
}

/** Lower and longer than Material's own, which was too busy under a video; a third of it was too flat (Andrian, 2026-12-15). */
private const val AMPLITUDE = 0.6f
