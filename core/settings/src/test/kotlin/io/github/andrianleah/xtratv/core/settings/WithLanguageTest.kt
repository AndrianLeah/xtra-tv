package io.github.andrianleah.xtratv.core.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.foundation.clickable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w960dp-h540dp-xhdpi")
class WithLanguageTest {
    @get:Rule val compose = createComposeRule()

    /** The whole screen changes at once, and keeps what it was doing. */
    @Test
    fun theTextsFollowTheLanguage() {
        var locale by mutableStateOf(Locale.ENGLISH)
        compose.setContent {
            WithLanguage(locale) {
                var presses by remember { mutableIntStateOf(0) }
                Column {
                    Text(stringResource(R.string.settings_off))
                    Text("pressed $presses", Modifier.clickable { presses++ })
                    Text(LocalConfiguration.current.locales[0].language)
                }
            }
        }
        compose.onNodeWithText("pressed 0").performClick()
        compose.onNodeWithText("Off").assertExists()
        locale = Locale.ITALIAN
        compose.waitForIdle()
        compose.onNodeWithText("Spento").assertExists()
        compose.onNodeWithText("it").assertExists()
        compose.onNodeWithText("pressed 1").assertExists()
        assertEquals("dates, numbers and fonts too", "it", Locale.getDefault().language)
    }

    /** A dialog is a window of its own, and starts again from the device's language (seen in the update dialog). */
    @Test
    fun aDialogIsInTheAppsLanguageToo() {
        compose.setContent {
            WithLanguage(Locale.ITALIAN) {
                Dialog(onDismissRequest = {}) { InAppLanguage { Text(stringResource(R.string.settings_off)) } }
            }
        }
        compose.onNodeWithText("Spento").assertExists()
    }

    /** Hilt finds the activity through the context. */
    @Test
    fun theActivityIsStillFound() {
        var found: Context? = null
        compose.setContent { WithLanguage(Locale.ITALIAN) { found = LocalContext.current } }
        compose.waitForIdle()
        var context = found
        while (context is ContextWrapper && context !is Activity) context = context.baseContext
        assertTrue(context is Activity)
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w960dp-h540dp-xhdpi")
    fun aRightToLeftDeviceReadsLeftToRight() {
        var direction: LayoutDirection? = null
        compose.setContent { WithLanguage(Locale.ENGLISH) { direction = LocalLayoutDirection.current } }
        compose.waitForIdle()
        assertEquals(LayoutDirection.Ltr, direction)
    }

    @Test
    fun textsOutsideTheScreensFollowToo() {
        val locale = MutableStateFlow(Locale.ENGLISH)
        val strings = LocaleStrings(ApplicationProvider.getApplicationContext(), locale)
        assertEquals("Off", strings.get(R.string.settings_off))
        locale.value = Locale.ITALIAN
        assertEquals("Spento", strings.get(R.string.settings_off))
    }
}
