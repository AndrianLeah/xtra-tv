package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.navigation.ZapList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZappingTest {
    private fun entry(login: String) = ZapEntry(login, login.uppercase(), null)
    private fun list(current: String) = ZapList(listOf(entry("anna"), entry("luna"), entry("zoe")), current)

    @Test
    fun anArrowOpensItsNeighbourWithTheListMovedToIt() {
        val zapping = Zapping(list("luna"))
        assertEquals(entry("anna") to entry("zoe"), zapping.neighbours)
        assertEquals(PlayerRoute("zoe", zap = list("zoe").encode(), arrivedFrom = "Next"), zapping.arrow(ZapDirection.Next))
        assertEquals(PlayerRoute("anna", zap = list("anna").encode(), arrivedFrom = "Previous"), zapping.arrow(ZapDirection.Previous))
    }

    @Test
    fun atTheEndOfTheListThereIsNoFurtherArrow() {
        assertNull(Zapping(list("zoe")).arrow(ZapDirection.Next))
    }

    @Test
    fun withoutAListThereAreNoArrows() {
        val zapping = Zapping(null)
        assertEquals(null to null, zapping.neighbours)
        assertNull(zapping.arrow(ZapDirection.Next))
        assertEquals(PlayerRoute("zoe"), zapping.raid("zoe"))
    }

    @Test
    fun aRaidedChannelOfTheListBecomesItsCurrentAndAnotherLeavesItAsItWas() {
        val zapping = Zapping(list("luna"))
        assertEquals(PlayerRoute("zoe", zap = list("zoe").encode()), zapping.raid("zoe"))
        assertEquals(PlayerRoute("driftwave", zap = list("luna").encode()), zapping.raid("driftwave"))
    }
}
