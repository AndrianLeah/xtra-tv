package io.github.andrianleah.xtratv.core.twitch

import org.junit.Assert.assertTrue
import org.junit.Test

/** Every query for a video, a clip or a channel asks Twitch for the fields the shared nodes read. */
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

    /** The picture's width is each query's own. */
    @Test
    fun everyQueryThatShowsAChannelAsksForItsNamePictureAndColour() {
        listOf(
            "live streams" to BrowseQueries.LIVE_QUERY,
            "category streams" to CategoryQueries.STREAMS_QUERY,
            "channel" to ChannelQueries.CHANNEL_QUERY,
            "clip" to ClipPlaybackQueries.CLIP_QUERY,
            "followed" to FollowQueries.FOLLOWED_CHANNELS_QUERY,
            "followed live" to FollowQueries.FOLLOWED_LIVE_QUERY,
            "stream" to ChannelQueries.STREAM_INFO_QUERY,
            "search" to SearchQueries.SEARCH_QUERY,
            "search group" to SearchQueries.SEARCH_GROUP_QUERY,
            "video" to VideoQueries.VIDEO_QUERY,
        ).forEach { (name, query) ->
            for (field in listOf("login", "displayName", "profileImageURL(", "primaryColorHex")) assertTrue("$name asks for $field", field in query)
        }
    }
}
