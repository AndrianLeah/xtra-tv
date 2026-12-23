@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import java.util.Locale
import kotlin.math.abs

// One of Material's shapes for each streamer and each person, always the same (docs, "Material 3 Expressive", rule 1).

/** Shapes that leave a face whole: none with deep petals or a top and a bottom. */
private val Own by lazy {
    listOf(
        MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.Cookie4Sided,
        MaterialShapes.Cookie12Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Cookie7Sided,
    ).map { FilledMorph(MaterialShapes.Circle, it) }
}

/** How many shapes there are to give out (the length of [Own]). */
internal const val SHAPES = 7

/** Works the shapes out ahead of time: the first card to take the focus would wait for all of them. Not on the main thread. */
fun prepareShapes() {
    val _ = Own.size
}

/** Which shape belongs to [key], a login or a person's id. */
fun shapeIndex(key: String): Int = key.lowercase(Locale.ROOT).hashCode().mod(SHAPES)

/** The shape of each of [ids], all different while there are enough of them. */
fun shapesOf(ids: List<String>): Map<String, Int> {
    val taken = mutableSetOf<Int>()
    return ids.associateWith { id ->
        val own = shapeIndex(id)
        val free = (0 until SHAPES).map { (own + it) % SHAPES }.firstOrNull { it !in taken } ?: own
        free.also { taken += it }
    }
}

/** [key]'s shape, [amount] of the way from the circle (0) to all of it (1, and past it while a spring settles). */
fun ownShape(key: String, amount: Float = 1f): Shape = ownShape(shapeIndex(key), amount)

fun ownShape(index: Int, amount: Float = 1f): Shape = fromCircle(Own[index], amount)

/**
 * Clips to the shape [index], [amount] of the way from the circle. [amount] is read when the picture is drawn, so its
 * animation composes nothing again.
 */
internal fun Modifier.clipToShape(index: Int, amount: () -> Float): Modifier = graphicsLayer {
    shape = ownShape(index, amount())
    clip = true
}

/** [amount] of the way along [morph], which starts as a circle: a plain circle until it leaves it, so a grid of them costs nothing. */
internal fun fromCircle(morph: FilledMorph, amount: Float): Shape = if (amount <= 0.001f) CircleShape else morph.shape(amount)

/** Material's [start] turning into its [end], each grown to reach its box's sides: Material draws some of them a little inside it. */
internal class FilledMorph(start: RoundedPolygon, end: RoundedPolygon) {
    private val morph = Morph(start, end)
    private val fillStart = fill(0f)
    private val fillEnd = fill(1f)

    /** [amount] of the way from its start (0) to its end (1, and past it while a spring settles). */
    fun shape(amount: Float): Shape = MorphShape(this, amount)

    /** Its outline [amount] of the way, in a box of [size]. */
    fun path(amount: Float, size: Size): Path {
        val path = Path()
        val grow = fillStart + (fillEnd - fillStart) * amount.coerceIn(0f, 1f)
        fun x(v: Float) = (0.5f + (v - 0.5f) * grow) * size.width
        fun y(v: Float) = (0.5f + (v - 0.5f) * grow) * size.height
        morph.asCubics(amount).forEachIndexed { i, c ->
            if (i == 0) path.moveTo(x(c.anchor0X), y(c.anchor0Y))
            path.cubicTo(x(c.control0X), y(c.control0Y), x(c.control1X), y(c.control1Y), x(c.anchor1X), y(c.anchor1Y))
        }
        path.close()
        return path
    }

    /** How much the shape at [progress] grows to reach its box's sides. */
    private fun fill(progress: Float): Float {
        val reach = morph.asCubics(progress).maxOf { curve ->
            (0..STEPS).maxOf { step -> curve.pointAt(step / STEPS.toFloat()).let { (x, y) -> maxOf(abs(x - 0.5f), abs(y - 0.5f)) } }
        }
        return 0.5f / reach
    }
}

/** Samples along a curve to find how far a shape reaches: the shapes' own geometry. */
private const val STEPS = 12

/** On the curve itself: its control points lie outside it. */
private fun Cubic.pointAt(t: Float): Pair<Float, Float> {
    val u = 1 - t
    fun along(a: Float, b: Float, c: Float, d: Float) = u * u * u * a + 3 * u * u * t * b + 3 * u * t * t * c + t * t * t * d
    return along(anchor0X, control0X, control1X, anchor1X) to along(anchor0Y, control0Y, control1Y, anchor1Y)
}

private data class MorphShape(val morph: FilledMorph, val amount: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = Outline.Generic(morph.path(amount, size))
}
