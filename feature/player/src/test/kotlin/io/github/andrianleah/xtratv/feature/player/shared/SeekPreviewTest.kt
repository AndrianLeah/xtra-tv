package io.github.andrianleah.xtratv.feature.player.shared

import androidx.compose.ui.graphics.ImageBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.andrianleah.xtratv.core.model.Storyboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
class SeekPreviewTest {
    private val board = Storyboard(listOf("a.jpg", "b.jpg"), cols = 5, rows = 5, width = 220, height = 124, intervalSeconds = 10, count = 50)

    @Test
    fun frameForASecond() {
        assertEquals(StoryboardFrame("b.jpg", col = 1, row = 0), board.frameAt(260))
        assertEquals(StoryboardFrame("a.jpg", col = 0, row = 0), board.frameAt(0))
        assertEquals(StoryboardFrame("a.jpg", col = 4, row = 1), board.frameAt(95))
    }

    @Test
    fun pastTheLastFrameShowsTheLastOne() {
        assertEquals(StoryboardFrame("b.jpg", col = 4, row = 4), board.frameAt(100_000))
    }

    @Test
    fun noFramesNoPreview() {
        assertNull(board.copy(images = emptyList()).frameAt(10))
    }

    @Test
    fun seekStepsGrowWhenHeld() {
        assertEquals(10_000L, seekStep(heldMs = 0))
        assertEquals(10_000L, seekStep(heldMs = 999))
        assertEquals(30_000L, seekStep(heldMs = 1_000))
    }

    /** Seeking past a sheet's last picture: the old sheet's cell shows another moment, so nothing shows until the new one is here. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aSheetOnlyGivesItsOwnPictures() {
        val picture = ImageBitmap(1, 1)
        val sheet = LoadedSheet("a.jpg", picture)
        assertSame(picture, sheet.pictureOf(board.frameAt(95)!!))
        assertNull(sheet.pictureOf(board.frameAt(260)!!))
    }
}
