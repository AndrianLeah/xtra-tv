package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.VideoType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The drop and default rules of the shared video, clip and game mappings. */
class NodeMappingTest {
    private fun video(json: String) = gqlJson.decodeFromString<VideoNodeJson>(json)
    private fun clip(json: String) = gqlJson.decodeFromString<ClipNodeJson>(json)
    private fun game(json: String) = gqlJson.decodeFromString<GameNodeJson>(json)

    @Test
    fun aVideoWithoutAnIdIsDropped() = assertNull(video("""{"title":"t"}""").toVideo("l", "L"))

    @Test
    fun aBareVideoGetsEmptyTitleZerosAndArchive() {
        val v = video("""{"id":"1","unknown":5}""").toVideo("l", "L")!!
        assertEquals("", v.title)
        assertEquals(0, v.lengthSeconds)
        assertEquals(0, v.views)
        assertNull(v.createdAt)
        assertEquals("l", v.channelLogin)
        assertEquals("L", v.channelName)
        assertEquals(videoType("SOMETHING_NEW"), video("""{"id":"1","broadcastType":"SOMETHING_NEW"}""").toVideo("l", "L")!!.type)
        assertEquals(VideoType.Archive, v.type)
    }

    @Test
    fun aVideoWithoutAnOwnerLoginIsDroppedAndOtherwiseNamedByTheOwner() {
        assertNull(video("""{"id":"1"}""").toOwnedVideo())
        assertNull(video("""{"id":"1","owner":{"displayName":"X"}}""").toOwnedVideo())
        assertNull(video("""{"owner":{"login":"a"}}""").toOwnedVideo())
        val v = video("""{"id":"1","owner":{"login":"a"}}""").toOwnedVideo()!!
        assertEquals("a", v.channelLogin)
        assertEquals("a", v.channelName)
        assertEquals("A", video("""{"id":"1","owner":{"login":"a","displayName":"A"}}""").toOwnedVideo()!!.channelName)
    }

    @Test
    fun aClipWithoutASlugIsDroppedAndABareOneGetsDefaults() {
        assertNull(clip("""{"title":"t"}""").toClip("l", "L"))
        val c = clip("""{"slug":"s"}""").toClip("l", "L")!!
        assertEquals("", c.title)
        assertEquals(0, c.durationSeconds)
        assertEquals(0, c.views)
        assertNull(c.clipper)
    }

    @Test
    fun aClipWithoutABroadcasterLoginIsDropped() {
        assertNull(clip("""{"slug":"s"}""").toBroadcastClip())
        assertNull(clip("""{"slug":"s","broadcaster":{"displayName":"X"}}""").toBroadcastClip())
        assertNull(clip("""{"broadcaster":{"login":"b"}}""").toBroadcastClip())
        assertEquals("b", clip("""{"slug":"s","broadcaster":{"login":"b"}}""").toBroadcastClip()!!.channelName)
    }

    @Test
    fun aBlankColourIsNone() {
        assertNull(gqlJson.decodeFromString<CasterJson>("""{"login":"l","primaryColorHex":""}""").colorHex)
        assertEquals("9146FF", gqlJson.decodeFromString<CasterJson>("""{"login":"l","primaryColorHex":"9146FF"}""").colorHex)
    }

    @Test
    fun aGameWithoutANameIsDroppedAndTheDisplayNameDefaultsToIt() {
        assertNull(game("""{"displayName":"D"}""").toCategory())
        val c = game("""{"name":"n"}""").toCategory()!!
        assertEquals("n", c.displayName)
        assertEquals(0, c.viewers)
    }
}
