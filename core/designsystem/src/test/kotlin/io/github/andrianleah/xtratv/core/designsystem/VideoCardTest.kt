package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.Video
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.text.TextLayoutResult
import org.robolectric.annotation.GraphicsMode
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import java.time.Instant
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class VideoCardTest {
    @get:Rule val compose = createComposeRule()

    /** The recording loader is process-wide: put Coil's default back after each test. */
    @OptIn(coil3.annotation.DelicateCoilApi::class)
    @After
    fun resetImageLoader() = SingletonImageLoader.reset()

    /** One height, the token's and the design file's: 398 × 302 px. */
    @Test
    fun theCardIs398By302() {
        compose.setContent {
            XtraTvTheme { VideoCard("A title", "3 days ago", null, "1:02:03", "3 days ago", 0.4f, null, {}, Modifier.testTag("card")) }
        }
        compose.onNodeWithTag("card").assertWidthIsEqualTo(398.px).assertHeightIsEqualTo(302.px)
    }

    private val now = Instant.parse("2026-12-18T08:00:00Z")

    @Test
    fun videoOverloadShowsDurationAndAge() {
        val video = Video("1", "A title", 3723, "2026-12-17T08:00:00Z", 10, null, "luna", "Luna")
        compose.setContent { XtraTvTheme { VideoCard(video, "Luna", now, {}) } }
        compose.onNodeWithText("1:02:03").assertIsDisplayed()
        compose.onNodeWithText("1 day ago").assertIsDisplayed()
    }

    /** Every image the cards ask Coil for, in order. */
    @OptIn(coil3.annotation.DelicateCoilApi::class)
    private fun recordRequestedImages(): List<Any> {
        val requested = mutableListOf<Any>()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).components {
                add(object : Interceptor {
                    override suspend fun intercept(chain: Interceptor.Chain): ImageResult { requested += chain.request.data; return chain.proceed() }
                })
            }.build(),
        )
        return requested
    }

    @Test
    fun clipOverloadUsesItsThumbnailAndDuration() {
        val requested = recordRequestedImages()
        val clip = Clip("slug", "A clip", 45, 10, "Rick", "https://cdn/clip.jpg", "2026-12-17T08:00:00Z", "luna", "Luna")
        compose.setContent { XtraTvTheme { VideoCard(clip, "Luna", now, {}) } }
        compose.waitForIdle()
        compose.onNodeWithText("0:45").assertIsDisplayed()
        compose.onNodeWithText("A clip").assertIsDisplayed()
        assertEquals(listOf<Any>("https://cdn/clip.jpg"), requested.distinct())
    }

    /** A channel's clips carry no age: no `now`, no age chip. */
    @Test
    fun clipOverloadWithoutNowShowsNoAge() {
        val clip = Clip("slug", "A clip", 45, 10, "Rick", null, "2026-12-17T08:00:00Z", "luna", "Luna")
        compose.setContent { XtraTvTheme { VideoCard(clip, "Luna", null, {}) } }
        compose.onNodeWithText("0:45").assertIsDisplayed()
        compose.onNodeWithText("1 day ago").assertDoesNotExist()
    }

    @Test
    fun videoOverloadUsesItsPreview() {
        val requested = recordRequestedImages()
        val video = Video("1", "A title", 60, null, 10, "https://cdn/video.jpg", "luna", "Luna")
        compose.setContent { XtraTvTheme { VideoCard(video, "Luna", now, {}) } }
        compose.waitForIdle()
        assertEquals(listOf<Any>("https://cdn/video.jpg"), requested.distinct())
    }

    /** The bar is the only thing a watched share changes: the same card with and without it draws differently. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun videoOverloadPassesWatchedThrough() {
        val video = Video("1", "A title", 60, null, 10, null, "luna", "Luna")
        compose.setContent {
            XtraTvTheme {
                Row {
                    VideoCard(video, "Luna", now, {}, Modifier.testTag("watched"), watched = 0.5f)
                    VideoCard(video, "Luna", now, {}, Modifier.testTag("unwatched"))
                }
            }
        }
        val watched = compose.onNodeWithTag("watched").captureToImage().asAndroidBitmap()
        val unwatched = compose.onNodeWithTag("unwatched").captureToImage().asAndroidBitmap()
        assertFalse(watched.sameAs(unwatched))
    }

    private fun lastLineBottomsInsideTheirBoxes(title: String) {
        compose.setContent {
            XtraTvTheme { VideoCard(title, "ルナ", null, "1:02:03", null, null, null, {}, Modifier.testTag("card")) }
        }
        val card = compose.onNodeWithTag("card").getUnclippedBoundsInRoot()
        for (text in listOf(title, "ルナ")) {
            val node = compose.onNodeWithText(text, useUnmergedTree = true)
            val box = node.getUnclippedBoundsInRoot()
            val results = mutableListOf<TextLayoutResult>()
            val _ = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            val layout = results.single()
            val lastBottom = layout.getLineBottom(layout.lineCount - 1)
            assertTrue("$text: last line bottom $lastBottom px is below its box ${layout.size.height} px", lastBottom <= layout.size.height + 0.5f)
            assertTrue("$text: box bottom ${box.bottom} is below the card ${(card.bottom - card.top)}", box.bottom <= (card.bottom - card.top))
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aJapaneseTitleKeepsItsLastLineWhole() = lastLineBottomsInsideTheirBoxes("日本語のタイトル：ルナの農場マラソン配信")

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aChineseTitleKeepsItsLastLineWhole() = lastLineBottomsInsideTheirBoxes("中文标题：露娜的农场马拉松直播回放")

    /** The bar is drawn by the card's first composition, not by an animation that starts from empty. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theWatchedBarIsThereOnTheFirstFrame() {
        val accent = AccentTones.shape.toArgb()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            XtraTvTheme { VideoCard("A title", "Luna", null, "1:00", null, 1f, null, {}, Modifier.testTag("card")) }
        }
        val card = compose.onNodeWithTag("card").captureToImage().asAndroidBitmap()
        val y = card.height * (224 - 4) / 302
        val pixels = (0 until card.width).map { card.getPixel(it, y) }
        assertTrue("no bar on the first frame: ${pixels.distinct().take(5)}", pixels.count { it == accent } > card.width / 2)
    }
}
