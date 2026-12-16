package io.github.andrianleah.xtratv.core.designsystem

import android.graphics.drawable.LayerDrawable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** `xtra.motion.opening`: the opening's 900 ms linear tween. */
private const val LEAVE_MS = 900

// The opening's own light sources, not lengths of the page. design/opening/light.py: the lights' pictures reach this far past the screen, and each beam comes from one point there.
private const val SCREEN_WIDTH = 1920f
private const val PAD = 320f
private val SteepSource = Offset(146f, -197f)
private val FlatSource = Offset(2111f, -317f)

/** How far each beam has swung aside when it is gone, in degrees: part of the opening's own light. */
private const val STEEP_SWING = 48f
private const val FLAT_SWING = -44f

/**
 * The opening over the app: the same picture, in the same place, as the window Android shows while the app starts
 * (`opening_window`), so going from one to the other is not seen. Once [leaving], the two beams swing aside like
 * searchlights and go out over the screen below, which has the focus all along. Nothing is left of it after ([onGone]).
 */
@Composable
fun Opening(leaving: Boolean, modifier: Modifier = Modifier, onGone: () -> Unit = {}) {
    var gone by remember { mutableStateOf(false) }
    if (gone) return
    val context = LocalContext.current
    val window = remember { context.getDrawable(R.drawable.opening_window) as LayerDrawable }
    val name = remember { window.findDrawableByLayerId(R.id.opening_name).mutate() }
    // The opening is drawn before any theme is in place (and Android's window behind it is the same black): the scheme's own `background`.
    val room = XtraColorScheme.background
    val steep = ImageBitmap.imageResource(R.drawable.opening_steep)
    val flat = ImageBitmap.imageResource(R.drawable.opening_flat)
    val cross = ImageBitmap.imageResource(R.drawable.opening_cross)
    val progress = remember { Animatable(0f) }
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        progress.animateTo(1f, tween(LEAVE_MS, easing = LinearEasing))
        gone = true
        onGone()
    }
    Canvas(modifier.fillMaxSize().testTag("opening")) {
        val done = progress.value
        // The room lights up first, so the beams are seen passing over the screen below.
        drawRect(room, alpha = 1f - FastOutSlowInEasing.transform((done * 1.5f).coerceAtMost(1f)))
        val swing = done * done * (2f - done)
        val light = 1f - done * done
        light(steep, light, STEEP_SWING * swing, SteepSource)
        light(flat, light, FLAT_SWING * swing, FlatSource)
        // Where they cross, and the name: gone before the beams have parted.
        val first = (1f - done * 3f).coerceAtLeast(0f)
        light(cross, first, 0f, Offset.Zero)
        window.setBounds(0, 0, size.width.roundToInt(), size.height.roundToInt())
        name.alpha = (first * 255).roundToInt()
        drawIntoCanvas { name.draw(it.nativeCanvas) }
    }
}

/** Adds a light to what is below it, as light does. */
private fun DrawScope.light(picture: ImageBitmap, alpha: Float, degrees: Float, source: Offset) {
    val px = size.width / SCREEN_WIDTH
    val pad = (PAD * px).roundToInt()
    withTransform({ rotate(degrees, source * px) }) {
        drawImage(
            picture,
            dstOffset = IntOffset(-pad, -pad),
            dstSize = IntSize(size.width.roundToInt() + 2 * pad, size.height.roundToInt() + 2 * pad),
            alpha = alpha,
            blendMode = BlendMode.Plus,
            filterQuality = FilterQuality.Low,
        )
    }
}
