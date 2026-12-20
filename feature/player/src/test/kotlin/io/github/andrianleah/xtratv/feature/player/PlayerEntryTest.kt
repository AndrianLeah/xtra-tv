package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.navigation.ClipRoute
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayerEntryTest {
    private val steps = mutableListOf<String>()

    /** Opened from that channel's page, Channel from Info goes back to it; from anywhere else it opens the page, as before. */
    @Test
    fun channelFromInfoGoesBackWhenOpenedFromThatChannel() {
        openChannel(fromChannel = true, back = { steps += "back" }, open = { steps += "open" })
        assertEquals(listOf("back"), steps)

        steps.clear()
        openChannel(fromChannel = false, back = { steps += "back" }, open = { steps += "open" })
        assertEquals(listOf("open"), steps)
    }

    @Test
    fun theChannelPageIsTheOnlyOneToSayItOpenedTheVideo() {
        assertFalse(VodRoute("1", "luna").fromChannel)
        assertFalse(ClipRoute("slug", "luna").fromChannel)
        assertFalse(PlayerRoute("luna").fromChannel)
    }

    /** A raid or an arrow builds its route with the default: the channel changed, so Channel opens that channel's page. */
    @Test
    fun aZapOrRaidRouteOpensTheChannelPage() {
        val route = PlayerRoute("mia", zap = "x", arrivedFrom = "NEXT")
        openChannel(route.fromChannel, back = { steps += "back" }, open = { steps += "open" })
        assertEquals(listOf("open"), steps)
        assertEquals(true, PlayerRoute("luna", fromChannel = true).fromChannel)
    }
}
