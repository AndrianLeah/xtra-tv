package io.github.andrianleah.xtratv.emoji

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.emoji2.text.EmojiCompatInitializer
import androidx.startup.InitializationProvider
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Emoji newer than the device's own font draw through EmojiCompat with the downloadable font: emoji2's start-up configures
 * it once, with the font provider of Google Play services. Robolectric never runs the start-up and has no font provider, so
 * what is checked here is what the app must declare for it to find the provider on a device; that a TV without one only
 * fails to load the font (and shows □ for new emoji) is emoji2's own behaviour, seen on the emulator.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EmojiStartupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** The app's manifest keeps emoji2's initializer (nothing removes it), so it runs once when the app starts. */
    @Test
    fun emojiCompatStartsWithTheApp() {
        val provider = ComponentName(context, InitializationProvider::class.java)
        val declared = context.packageManager.getProviderInfo(provider, PackageManager.GET_META_DATA).metaData.keySet()
        assertTrue("$declared", EmojiCompatInitializer::class.java.name in declared)
    }

    /** The app's own manifest declares the query for the emoji font action, or package visibility hides the provider from emoji2. */
    @Test
    fun theManifestQueriesTheEmojiFontProvider() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val queries = Regex("<queries>.*?</queries>", RegexOption.DOT_MATCHES_ALL).find(manifest)?.value.orEmpty()
        assertTrue(queries, "androidx.content.action.LOAD_EMOJI_FONT" in queries)
    }
}
