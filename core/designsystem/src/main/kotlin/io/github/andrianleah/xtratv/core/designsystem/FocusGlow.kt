package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

/**
 * The focused card's container (mockup "Stream card" and "Video card", State=Focused): `focus-inset` around the card, the
 * `extra-large` corner, in the [tones] of [brand] with a soft glow, grown by [progress] from 0 to 1.
 */
@Composable
internal fun Modifier.focusGlow(progress: Float, tones: FocusTones, brand: Color): Modifier {
    val reach = XtraTheme.space.focusInset
    val blur = XtraTheme.size.cardGlow
    val corner = MaterialTheme.shapes.extraLarge.topStart
    return drawBehind {
        if (progress <= 0f) return@drawBehind
        val inset = reach.toPx() * progress
        val topLeft = Offset(-inset, -inset)
        val box = Size(size.width + 2 * inset, size.height + 2 * inset)
        val radius = CornerRadius(corner.toPx(size, this))
        drawGlow(topLeft, box, radius, tones.container, brand.copy(alpha = GLOW_ALPHA * progress), blur.toPx())
        drawRoundRect(tones.container.copy(alpha = progress), topLeft, box, radius)
    }
}

/**
 * A focused tile's glow all around (`card/glow`), the same as a focused card's: [glow] spreads from the edge of [shape],
 * under the [container] its owner draws on top (a person's tile in Who's watching?).
 */
@Composable
fun Modifier.tileGlow(container: Color, glow: Color, shape: CornerBasedShape): Modifier {
    val blur = XtraTheme.size.cardGlow
    return drawBehind {
        drawGlow(Offset.Zero, size, CornerRadius(shape.topStart.toPx(size, this)), container, glow.copy(alpha = GLOW_ALPHA), blur.toPx())
    }
}

private fun DrawScope.drawGlow(topLeft: Offset, box: Size, radius: CornerRadius, fill: Color, glow: Color, blurPx: Float) {
    drawIntoCanvas { canvas ->
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = fill.toArgb()
            setShadowLayer(blurPx / 2f, 0f, 0f, glow.toArgb())
        }
        canvas.nativeCanvas.drawRoundRect(topLeft.x, topLeft.y, topLeft.x + box.width, topLeft.y + box.height, radius.x, radius.y, paint)
    }
}

/** How strong the glow is at full focus: a ratio of its own drawing, not a length. */
private const val GLOW_ALPHA = 0.22f
