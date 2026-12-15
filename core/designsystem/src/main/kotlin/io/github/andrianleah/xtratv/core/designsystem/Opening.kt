package io.github.andrianleah.xtratv.core.designsystem

import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag

private const val LEAVE_MS = 650

/** How far the light has opened when it is gone. */
private const val OPEN_SCALE = 1.9f

/**
 * The opening over the app: the same picture, in the same place, as the window Android shows while the app starts
 * (`opening_window`), so going from one to the other is not seen. Once [leaving], the light opens towards the viewer
 * and fades over the screen below, which has the focus all along. Nothing is left of it after.
 */
@Composable
fun Opening(leaving: Boolean, modifier: Modifier = Modifier) {
    var gone by remember { mutableStateOf(false) }
    if (gone) return
    val context = LocalContext.current
    val picture = remember { context.getDrawable(R.drawable.opening_window) as LayerDrawable }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(leaving) {
        if (!leaving) return@LaunchedEffect
        progress.animateTo(1f, tween(LEAVE_MS, easing = FastOutSlowInEasing))
        gone = true
    }
    Box(modifier.fillMaxSize().testTag("opening")) {
        Layer(
            picture, R.id.opening_beams,
            Modifier.graphicsLayer {
                val scale = 1f + (OPEN_SCALE - 1f) * progress.value
                scaleX = scale
                scaleY = scale
                alpha = 1f - progress.value
            },
        )
        // The name goes first: the page's own title comes in above it.
        Layer(picture, R.id.opening_name, Modifier.graphicsLayer { alpha = (1f - progress.value * 2.5f).coerceAtLeast(0f) })
    }
}

/** One layer of the opening's window, drawn where the window has it. */
@Composable
private fun Layer(picture: LayerDrawable, id: Int, modifier: Modifier) {
    val layer: Drawable = remember(picture) { picture.findDrawableByLayerId(id) }
    Canvas(modifier.fillMaxSize()) {
        picture.setBounds(0, 0, size.width.toInt(), size.height.toInt())
        drawIntoCanvas { layer.draw(it.nativeCanvas) }
    }
}
