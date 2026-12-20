package io.github.andrianleah.xtratv.emoji

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.emoji2.text.EmojiCompat
import androidx.emoji2.text.EmojiCompatInitializer
import androidx.startup.InitializationProvider
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Emoji newer than the device's own font draw through EmojiCompat with the downloadable font: emoji2's own start-up
 * configures it once, with the font provider of Google Play services when the TV has it, and does nothing when it has not.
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

    /** No font provider on this device (as on a TV without Google services): EmojiCompat stays unconfigured and the app runs on. */
    @Test
    fun withoutAFontProviderNothingIsConfiguredAndNothingBreaks() {
        assertEquals(false, EmojiCompat.isConfigured())
    }
}
