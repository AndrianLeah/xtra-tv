package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
        drawIntoCanvas { canvas ->
            val glow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = tones.container.toArgb()
                setShadowLayer(blur.toPx() / 2f, 0f, 0f, brand.copy(alpha = GLOW_ALPHA * progress).toArgb())
            }
            canvas.nativeCanvas.drawRoundRect(topLeft.x, topLeft.y, topLeft.x + box.width, topLeft.y + box.height, radius.x, radius.y, glow)
        }
        drawRoundRect(tones.container.copy(alpha = progress), topLeft, box, radius)
    }
}

/** How strong the glow is at full focus: a ratio of its own drawing, not a length. */
private const val GLOW_ALPHA = 0.22f
