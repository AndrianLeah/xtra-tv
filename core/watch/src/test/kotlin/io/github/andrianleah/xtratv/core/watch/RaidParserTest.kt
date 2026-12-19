package io.github.andrianleah.xtratv.core.watch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Raid messages as Twitch sends them on `raid.<channel>`, with invented channels. */
class RaidParserTest {
    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResourceAsStream("hermes/$name")) { "no fixture $name" }.readBytes().decodeToString()

    private val raidId = "6f1d2c3a-0000-4000-8000-00000000r001"

    @Test
    fun anUpdateIsARaidUpdate() {
        val raid = (RaidParser.fromHermes(fixture("raid_update.json")) as HermesEvent.RaidUpdate).raid
        assertEquals(raidId, raid.id)
        assertEquals("1002", raid.targetId)
        assertEquals("driftwave", raid.targetLogin)
        assertEquals("DriftWave", raid.targetName)
        assertTrue(raid.targetPicture!!.endsWith("profile_image-300x300.png"))
        assertEquals("Forza Horizon 5", raid.targetCategory)
        assertEquals(1100, raid.targetViewers)
        assertEquals(1797662869L, raid.createdAtSec)
        assertEquals(90, raid.forceSeconds)
        assertEquals(2, raid.jitterSeconds)
    }

    @Test
    fun goIsRaidGo() {
        val event = RaidParser.fromHermes(fixture("raid_go.json"))
        assertEquals("1002", (event as HermesEvent.RaidGo).raid.targetId)
    }

    @Test
    fun cancelIsRaidCancel() {
        assertEquals(HermesEvent.RaidCancel(raidId), RaidParser.fromHermes(fixture("raid_cancel.json")))
    }

    @Test
    fun anUnknownTypeIsNothing() {
        assertNull(RaidParser.fromHermes(fixture("raid_update.json").replace("raid_update_v2", "raid_something_v2")))
        assertNull(RaidParser.fromHermes("not json"))
    }

    @Test
    fun aRaidWithoutTargetIsNothing() {
        assertNull(RaidParser.fromHermes(fixture("raid_update.json").replace("\"target_login\"", "\"target_logon\"")))
        assertNull(RaidParser.fromHermes(fixture("raid_update.json").replace("\"target_id\"", "\"target_idx\"")))
        assertNull(RaidParser.fromHermes(fixture("raid_update.json").replace("\"id\":\"$raidId\",", "")))
    }

    @Test
    fun timeLeftCountsDownAndStopsAtZero() {
        val raid = (RaidParser.fromHermes(fixture("raid_update.json")) as HermesEvent.RaidUpdate).raid
        assertEquals(42, raid.leftSeconds((1797662869L + 48) * 1000))
        assertEquals(0, raid.leftSeconds((1797662869L + 200) * 1000))
    }
}
