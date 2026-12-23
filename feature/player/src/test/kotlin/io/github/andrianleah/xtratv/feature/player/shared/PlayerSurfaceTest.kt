package io.github.andrianleah.xtratv.feature.player.shared

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The app's one player outlives every screen that shows it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerSurfaceTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun aScreenThatGoesLetsGoOfThePlayer() {
        val real = ExoPlayer.Builder(ApplicationProvider.getApplicationContext()).build()
        val listeners = mutableListOf<Player.Listener>()
        val player = object : ForwardingPlayer(real) {
            override fun addListener(listener: Player.Listener) { listeners += listener; super.addListener(listener) }
            override fun removeListener(listener: Player.Listener) { listeners -= listener; super.removeListener(listener) }
        }
        val shown = mutableStateOf(true)
        compose.setContent { if (shown.value) PlayerSurface(player) }
        compose.waitForIdle()
        assertTrue("the view listens while it shows", listeners.isNotEmpty())

        shown.value = false
        compose.waitForIdle()
        assertEquals(emptyList<Player.Listener>(), listeners)
        real.release()
    }
}
