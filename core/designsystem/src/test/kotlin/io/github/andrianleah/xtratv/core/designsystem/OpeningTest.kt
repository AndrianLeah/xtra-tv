package io.github.andrianleah.xtratv.core.designsystem

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class OpeningTest {
    @get:Rule val compose = createComposeRule()

    private fun Bitmap.at(x: Int, y: Int) = getPixel(x * width / 1920, y * height / 1080).let { intArrayOf(Color.red(it), Color.green(it), Color.blue(it)) }

    private fun window(): Bitmap = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888).also {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val picture = checkNotNull(context.getDrawable(R.drawable.opening_window))
        picture.setBounds(0, 0, 1920, 1080)
        picture.draw(Canvas(it))
    }

    /** Android's window, then the app's three lights added up: a difference would show as a flicker at every start. */
    @Test
    fun theAppGoesOnFromTheWindowUnseen() {
        compose.setContent { XtraTvTheme { Opening(leaving = false) } }
        val app = compose.onRoot().captureToImage().asAndroidBitmap()
        val android = window()
        var most = 0
        var sum = 0L
        var count = 0
        for (y in 8 until 1080 step 24) for (x in 8 until 1920 step 24) {
            val a = app.at(x, y)
            val b = android.at(x, y)
            for (c in 0..2) {
                most = maxOf(most, abs(a[c] - b[c]))
                sum += abs(a[c] - b[c])
                count++
            }
        }
        assertTrue("on average ${sum.toFloat() / count} levels apart", sum.toFloat() / count < 2f)
        assertTrue("at most $most levels apart", most <= 24)
        assertTrue("there is light to compare", android.at(520, 520).sum() > 400)
    }

    /** The beams swing aside as they fade, so where they crossed the screen below is seen while there is still light. */
    @Test
    fun theBeamsMoveAsideOverTheScreenBelow() {
        compose.mainClock.autoAdvance = false
        var leaving by mutableStateOf(false)
        compose.setContent {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF004000)))
            XtraTvTheme { Opening(leaving) }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnUiThread { leaving = true }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(480)
        compose.waitForIdle()
        val half = compose.onRoot().captureToImage().asAndroidBitmap()
        assertTrue("the screen below shows on the dark right", half.at(1700, 900)[1] > 20)
        val light = (0 until 1920 step 24).sumOf { x -> half.at(x, 700).let { it[0] + it[2] } }
        assertTrue("there is still light over it", light > 500)
    }
}
