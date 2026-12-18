package io.github.andrianleah.xtratv.core.twitch

import org.junit.Assert.assertTrue
import org.junit.Test

/** Every query for a video or a clip asks Twitch for the fields the shared nodes read. */
class QueryFieldsTest {
    @Test
    fun everyVideoQueryAsksForTheVideoFields() {
        listOf(
            "channel" to ChannelQueries.VIDEOS_QUERY,
            "category" to CategoryQueries.VIDEOS_QUERY,
            "followed" to FollowQueries.FOLLOWED_VIDEOS_QUERY,
            "search" to SearchQueries.SEARCH_QUERY,
            "search group" to SearchQueries.SEARCH_GROUP_QUERY,
        ).forEach { (name, query) -> assertTrue("$name asks for $VIDEO_FIELDS", VIDEO_FIELDS in query) }
    }

    @Test
    fun bothClipQueriesAskForTheClipFields() {
        listOf("channel" to ChannelQueries.CLIPS_QUERY, "category" to CategoryQueries.CLIPS_QUERY)
            .forEach { (name, query) -> assertTrue("$name asks for $CLIP_FIELDS", CLIP_FIELDS in query) }
    }
}
