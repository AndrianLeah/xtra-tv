package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.ImageResult
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A channel's preview has one address for ever, and a new picture behind it every few minutes. */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class LivePreviewTest {
    @get:Rule val compose = createComposeRule()

    /** The recording loader is process-wide: put Coil's default back after each test. */
    @After
    fun resetImageLoader() = SingletonImageLoader.reset()

    private val url = "https://cdn/live_user_luna-640x360.jpg"
    private val minute = 60_000L

    @Test
    fun aPictureIsKeptForFiveMinutes() {
        val key = previewKey(url, 100 * minute)
        assertEquals(key, previewKey(url, 105 * minute - 1))
        assertNotEquals(key, previewKey(url, 105 * minute))
        assertNotEquals("each channel has its own", key, previewKey("https://cdn/live_user_nova-640x360.jpg", 100 * minute))
    }

    /** The one before it stays on screen until the new one is there; on the disk it would only take the room of pictures that last. */
    @Test
    fun aLaterPictureIsAskedForAgain() {
        val asked = mutableListOf<ImageRequest>()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(ApplicationProvider.getApplicationContext<android.content.Context>()).components {
                add(object : Interceptor {
                    override suspend fun intercept(chain: Interceptor.Chain): ImageResult { asked += chain.request; return chain.proceed() }
                })
            }.build(),
        )
        compose.setContent { XtraTvTheme { Column { LivePreview(url, nowMs = { 100 * minute }); LivePreview(url, nowMs = { 106 * minute }) } } }
        compose.waitForIdle()

        val byKey = asked.associateBy { it.memoryCacheKey }
        assertEquals(setOf(previewKey(url, 100 * minute), previewKey(url, 106 * minute)), byKey.keys)
        val later = checkNotNull(byKey[previewKey(url, 106 * minute)])
        assertEquals(url, later.data)
        assertEquals(previewKey(url, 100 * minute), later.placeholderMemoryCacheKey?.key)
        assertEquals(CachePolicy.DISABLED, later.diskCachePolicy)
    }
}
