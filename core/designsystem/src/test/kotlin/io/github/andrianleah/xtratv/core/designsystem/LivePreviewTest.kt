package io.github.andrianleah.xtratv.core.designsystem

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import coil3.ColorImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.ImageResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.IOException

/** A channel's preview has one address for ever, and a new picture behind it every few minutes. */
@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LivePreviewTest {
    @get:Rule val compose = createComposeRule()

    private val url = "https://cdn/live_user_luna-640x360.jpg"
    private val minute = 60_000L

    /** The time the previews read. */
    private var now = 100 * minute

    /** What was asked of the image loader, and what Twitch answers to each: a picture all of one colour, or none. */
    private val asked = mutableListOf<ImageRequest>()
    private var answer: suspend () -> Color? = { Color.Red }

    private val loader by lazy {
        ImageLoader.Builder(ApplicationProvider.getApplicationContext<Context>())
            .fetcherCoroutineContext(Dispatchers.Unconfined)
            .components {
                add(object : Interceptor {
                    override suspend fun intercept(chain: Interceptor.Chain): ImageResult { asked += chain.request; return chain.proceed() }
                })
                add(Fetcher.Factory<Uri> { _, _, _ ->
                    Fetcher { ImageFetchResult(ColorImage((answer() ?: throw IOException("down")).toArgb(), 640, 360), isSampled = false, DataSource.NETWORK) }
                })
            }
            .build()
    }

    /** The loader is process-wide: Coil's default is put back after each test. */
    @Before
    fun setImageLoader() = SingletonImageLoader.setUnsafe(loader)

    @After
    fun resetImageLoader() = SingletonImageLoader.reset()

    private val tag = Modifier.size(398.px, 224.px).testTag("preview")

    /** The colour of the picture on the screen now. */
    private fun shown(): Color = compose.onNodeWithTag("preview").captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2] }

    /** [minutes] pass on the TV, with the page on the screen. */
    private fun pass(minutes: Long) {
        now += minutes * minute
        compose.mainClock.advanceTimeBy(minutes * minute)
        compose.waitForIdle()
    }

    /** Another app is in front, and Android asks this one for its memory: the image loader forgets every picture. */
    private fun giveTheMemoryBack() {
        compose.runOnIdle { ApplicationProvider.getApplicationContext<Application>().onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) }
        assertEquals(0L, loader.memoryCache!!.size)
    }

    @Test
    fun aPictureIsKeptForFiveMinutes() {
        val key = previewKey(url, 100 * minute)
        assertEquals(key, previewKey(url, 105 * minute - 1))
        assertNotEquals(key, previewKey(url, 105 * minute))
        assertNotEquals("each channel has its own", key, previewKey("https://cdn/live_user_nova-640x360.jpg", 100 * minute))
    }

    /** On the disk it would only take the room of pictures that last. */
    @Test
    fun aPictureStaysOffTheDisk() {
        compose.setContent { XtraTvTheme { LivePreview(url, tag) { now } } }
        compose.waitForIdle()
        assertEquals(url, asked.single().data)
        assertEquals(CachePolicy.DISABLED, asked.single().diskCachePolicy)
    }

    /** A page left open: its previews are asked for again every five minutes, and only the last picture of each is remembered. */
    @Test
    fun aPictureStillOnThePageIsAskedForAgain() {
        compose.setContent { XtraTvTheme { LivePreview(url, tag) { now } } }
        compose.waitForIdle()
        assertEquals(Color.Red, shown())
        pass(4)
        assertEquals("still young", 1, asked.size)

        answer = { Color.Blue }
        pass(1)
        assertEquals(listOf(100, 105).map { previewKey(url, it * minute) }, asked.map { it.memoryCacheKey })
        assertEquals(Color.Blue, shown())
        assertEquals(listOf(previewKey(url, 105 * minute)), loader.memoryCache!!.keys.map { it.key })

        pass(5)
        assertEquals("and again", 3, asked.size)
    }

    /** While the new picture comes, and for good when it does not, the last one stays. */
    @Test
    fun theLastPictureStaysWhenTheNextDoesNotLoad() {
        compose.setContent { XtraTvTheme { LivePreview(url, tag) { now } } }
        compose.waitForIdle()
        assertEquals(Color.Red, shown())

        val next = CompletableDeferred<Color?>()
        answer = { next.await() }
        pass(5)
        assertEquals(2, asked.size)
        assertEquals("on its way", Color.Red, shown())
        next.complete(null)
        compose.waitForIdle()
        assertEquals("failed", Color.Red, shown())

        answer = { Color.Blue }
        pass(5)
        assertEquals("the next one is asked for all the same", Color.Blue, shown())
    }

    /** Back from a stream watched for a while, the page is made anew: the pictures it showed before are there until the new ones are. */
    @Test
    fun theLastPictureIsShownAfterALongAbsence() {
        var page by mutableStateOf(true)
        compose.setContent { XtraTvTheme { if (page) LivePreview(url, tag) { now } } }
        compose.waitForIdle()
        assertEquals(Color.Red, shown())
        compose.runOnIdle { page = false }
        pass(25)
        assertEquals("nobody looks at it", 1, asked.size)

        val next = CompletableDeferred<Color?>()
        answer = { next.await() }
        compose.runOnIdle { page = true }
        compose.waitForIdle()
        assertEquals(Color.Red, shown())
        next.complete(Color.Blue)
        compose.waitForIdle()
        assertEquals(Color.Blue, shown())
    }

    /** Home and back: the page and its pictures are still there, and none of them is left empty while the next one comes or when it does not. */
    @Test
    fun thePictureOnThePageStaysWhenTheMemoryWasGivenBack() {
        compose.setContent { XtraTvTheme { LivePreview(url, tag) { now } } }
        compose.waitForIdle()
        assertEquals(Color.Red, shown())
        giveTheMemoryBack()

        val next = CompletableDeferred<Color?>()
        answer = { next.await() }
        pass(5)
        assertEquals(2, asked.size)
        assertEquals("on its way", Color.Red, shown())
        next.complete(null)
        compose.waitForIdle()
        assertEquals("failed", Color.Red, shown())
    }

    /** The same on a page made anew, where nothing has loaded yet and the picture is the one from before. */
    @Test
    fun thePictureFromBeforeStaysWhenTheMemoryWasGivenBack() {
        var page by mutableStateOf(true)
        compose.setContent { XtraTvTheme { if (page) LivePreview(url, tag) { now } } }
        compose.waitForIdle()
        compose.runOnIdle { page = false }
        pass(5)

        val next = CompletableDeferred<Color?>()
        answer = { next.await() }
        compose.runOnIdle { page = true }
        compose.waitForIdle()
        assertEquals(Color.Red, shown())
        giveTheMemoryBack()
        next.complete(null)
        compose.waitForIdle()
        assertEquals(2, asked.size)
        assertEquals("failed", Color.Red, shown())
    }

    /** The TV slept with the page open, and its timers with it: the picture is asked for as soon as the page shows again, not minutes later. */
    @Test
    fun aPictureIsAskedForWhenThePageShowsAgain() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        compose.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { XtraTvTheme { LivePreview(url, tag) { now } } } }
        compose.waitForIdle()
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        now += 60 * minute
        compose.waitForIdle()
        assertEquals(1, asked.size)

        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.waitForIdle()
        assertEquals(2, asked.size)
    }
}
