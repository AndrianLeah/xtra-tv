package io.github.andrianleah.xtratv.feature.player.shared

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** One player opens in the place of another (an arrow, a raid): while the second fades in, both are on the activity's one view. */
@RunWith(RobolectricTestRunner::class)
class PlayerRootTest {
    @get:Rule val compose = createComposeRule()

    /** Or the TV would go dark over a stream that plays, five minutes after the arrow. */
    @Test
    fun aPlayerThatGoesLeavesTheTvOnForTheNextOne() {
        lateinit var view: View
        val first = mutableStateOf(true)
        val second = mutableStateOf(false)
        compose.setContent {
            view = LocalView.current
            XtraTvTheme {
                if (first.value) Playing()
                if (second.value) Playing()
            }
        }
        compose.waitForIdle()
        assertTrue("the first plays", view.keepScreenOn)

        second.value = true
        compose.waitForIdle()
        first.value = false
        compose.waitForIdle()
        assertTrue("the second still plays", view.keepScreenOn)

        second.value = false
        compose.waitForIdle()
        assertFalse("no player is left", view.keepScreenOn)
    }

    @Composable
    private fun Playing() = PlayerRoot(rememberPlayerShell(onLeave = {}), awake = true, keysTaken = false, tickPaused = { false }) {}
}
