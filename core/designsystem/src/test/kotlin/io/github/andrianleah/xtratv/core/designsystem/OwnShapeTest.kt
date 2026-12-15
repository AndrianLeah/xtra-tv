package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** docs/superpowers/specs/2026-12-15-material-3-expressive-design.md, rule 1. */
@RunWith(RobolectricTestRunner::class)
class OwnShapeTest {
    @Test
    fun aStreamerAlwaysHasTheSameShape() {
        assertEquals(shapeIndex("lunaplays"), shapeIndex("lunaplays"))
        assertEquals("Twitch writes names in capitals too", shapeIndex("lunaplays"), shapeIndex("LunaPlays"))
    }

    @Test
    fun everyShapeIsSomebodys() {
        val used = (1..200).map { shapeIndex("channel$it") }.toSet()
        assertEquals((0 until SHAPES).toSet(), used)
    }

    /** At rest a picture is round, and a plain circle: a grid of them costs nothing. */
    @Test
    fun atRestItIsACircle() = assertEquals(CircleShape, ownShape("lunaplays", 0f))

    @Test
    fun itsOwnShapeFillsTheBoxAndNoMore() {
        repeat(SHAPES) { index ->
            val outline = ownShape(index, 1f).createOutline(Size(100f, 100f), LayoutDirection.Ltr, Density(1f)) as Outline.Generic
            val box = outline.path.getBounds()
            assertTrue("$index: $box", box.left > -1f && box.top > -1f && box.right < 101f && box.bottom < 101f && box.width > 88f && box.height > 88f)
        }
    }

    /** The people on one TV are told apart by their shapes, whatever their ids. */
    @Test
    fun peopleOnOneTvHaveDifferentShapes() {
        val ids = (1..5).map { "person$it" }
        repeat(50) { round ->
            val shapes = shapesOf(ids.map { "$it-$round" })
            assertEquals(5, shapes.values.toSet().size)
        }
        assertNotEquals(shapesOf(listOf("a", "a2"))["a"], shapesOf(listOf("a", "a2"))["a2"])
    }
}
