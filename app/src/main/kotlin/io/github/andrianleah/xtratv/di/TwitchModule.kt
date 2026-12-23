package io.github.andrianleah.xtratv.di

import android.content.Context
import androidx.core.content.edit
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.accounts.CurrentTokens
import io.github.andrianleah.xtratv.core.accounts.PrefsPersonTokens
import io.github.andrianleah.xtratv.core.network.appHttpClient
import io.github.andrianleah.xtratv.core.twitch.ApplicationScope
import io.github.andrianleah.xtratv.core.twitch.BrowseQueries
import io.github.andrianleah.xtratv.core.twitch.CategoryFollowSource
import io.github.andrianleah.xtratv.core.twitch.CategoryQueries
import io.github.andrianleah.xtratv.core.twitch.CategorySource
import io.github.andrianleah.xtratv.core.twitch.ChannelFollows
import io.github.andrianleah.xtratv.core.twitch.ChannelQueries
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ChapterQueries
import io.github.andrianleah.xtratv.core.twitch.ChapterSource
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackQueries
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
import io.github.andrianleah.xtratv.core.twitch.DeviceCodeAuth
import io.github.andrianleah.xtratv.core.twitch.DeviceSignIn
import io.github.andrianleah.xtratv.core.twitch.FollowQueries
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowedCategoriesSource
import io.github.andrianleah.xtratv.core.twitch.FollowedChannelsSource
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.FollowedVideosSource
import io.github.andrianleah.xtratv.core.twitch.GqlClient
import io.github.andrianleah.xtratv.core.twitch.IdentityQueries
import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import io.github.andrianleah.xtratv.core.twitch.LiveStreamsSource
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.PlaybackTokens
import io.github.andrianleah.xtratv.core.twitch.PointsQueries
import io.github.andrianleah.xtratv.core.twitch.PointsSource
import io.github.andrianleah.xtratv.core.twitch.PopularLiveSource
import io.github.andrianleah.xtratv.core.twitch.PredictionQueries
import io.github.andrianleah.xtratv.core.twitch.RecordingFinder
import io.github.andrianleah.xtratv.core.twitch.RecordingLookup
import io.github.andrianleah.xtratv.core.twitch.RecordingSource
import io.github.andrianleah.xtratv.core.twitch.ScheduleSource
import io.github.andrianleah.xtratv.core.twitch.SearchGroupSource
import io.github.andrianleah.xtratv.core.twitch.SearchQueries
import io.github.andrianleah.xtratv.core.twitch.SearchSource
import io.github.andrianleah.xtratv.core.twitch.SignedIn
import io.github.andrianleah.xtratv.core.twitch.StoryboardSource
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import io.github.andrianleah.xtratv.core.twitch.StreamSource
import io.github.andrianleah.xtratv.core.twitch.TokenProvider
import io.github.andrianleah.xtratv.core.twitch.TopCategoriesSource
import io.github.andrianleah.xtratv.core.twitch.VideoDetailsSource
import io.github.andrianleah.xtratv.core.twitch.VideoQueries
import io.github.andrianleah.xtratv.core.twitch.VideosSource
import io.github.andrianleah.xtratv.core.twitch.ViewingHistoryQueries
import io.github.andrianleah.xtratv.core.twitch.ViewingHistorySource
import io.github.andrianleah.xtratv.core.twitch.VodCommentsQueries
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import io.github.andrianleah.xtratv.core.twitch.VodResolver
import io.github.andrianleah.xtratv.core.twitch.VodSource
import io.github.andrianleah.xtratv.core.twitch.newDeviceId
import io.github.andrianleah.xtratv.core.watch.PredictionSource
import io.github.andrianleah.xtratv.core.watch.TwitchPredictions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.time.Clock
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TwitchModule {
    private const val DEVICE_ID = "device_id"

    @Provides @Singleton
    fun http(): OkHttpClient = appHttpClient()

    /** The wall clock: how old what is on screen is. */
    @Provides fun clock(): Clock = Clock.systemUTC()

    /** Whoever is watching now (Plan 8: one sign-in per person, `PeopleModule`). */
    @Provides fun signedIn(store: CurrentTokens): SignedIn = store
    @Provides fun tokenProvider(store: CurrentTokens): TokenProvider = store

    @Provides @Singleton
    fun deviceCodeAuth(http: OkHttpClient): DeviceCodeAuth = DeviceCodeAuth(http)

    @Provides fun deviceSignIn(auth: DeviceCodeAuth): DeviceSignIn = auth

    /** One device id for the app's own requests, kept across launches as the Twitch apps do. */
    @Provides @Singleton
    fun gql(@ApplicationContext context: Context, http: OkHttpClient, tokens: TokenProvider): GqlClient {
        val prefs = context.getSharedPreferences(PrefsPersonTokens.TV_PREFS, Context.MODE_PRIVATE)
        val deviceId = prefs.getString(DEVICE_ID, null)
            ?: newDeviceId().also { prefs.edit { putString(DEVICE_ID, it) } }
        return GqlClient(http, tokens, deviceId)
    }

    @Provides @Singleton fun searchQueries(gql: GqlClient): SearchQueries = SearchQueries(gql)
    @Provides fun search(q: SearchQueries): SearchSource = q
    @Provides fun searchGroups(q: SearchQueries): SearchGroupSource = q
    @Provides fun identity(gql: GqlClient): IdentitySource = IdentityQueries(gql)
    @Provides @Singleton fun categoryQueries(gql: GqlClient): CategoryQueries = CategoryQueries(gql)
    @Provides fun categorySource(q: CategoryQueries): CategorySource = q
    @Provides @Singleton @ApplicationScope fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Provides @Singleton fun pendingFollows(): PendingFollows = PendingFollows()
    @Provides @Singleton @ChannelFollows fun pendingChannelFollows(): PendingFollows = PendingFollows()
    @Provides fun categoryFollowSource(q: CategoryQueries): CategoryFollowSource = q
    @Provides fun followedCategories(q: CategoryQueries): FollowedCategoriesSource = q
    @Provides @Singleton fun browseQueries(gql: GqlClient): BrowseQueries = BrowseQueries(gql)
    @Provides @Singleton fun channelQueries(gql: GqlClient): ChannelQueries = ChannelQueries(gql)
    @Provides @Singleton fun followQueries(gql: GqlClient): FollowQueries = FollowQueries(gql)
    @Provides fun followSource(q: FollowQueries): FollowSource = q
    @Provides fun followedLive(q: FollowQueries): FollowedLiveSource = q
    @Provides fun followedChannels(q: FollowQueries): FollowedChannelsSource = q
    @Provides fun followedVideos(q: FollowQueries): FollowedVideosSource = q
    @Provides fun popularLive(q: BrowseQueries): PopularLiveSource = q
    @Provides fun liveStreams(q: BrowseQueries): LiveStreamsSource = q
    @Provides fun topCategories(q: BrowseQueries): TopCategoriesSource = q
    @Provides fun channel(q: ChannelQueries): ChannelSource = q
    @Provides fun streamInfo(q: ChannelQueries): StreamInfoSource = q
    @Provides fun videos(q: ChannelQueries): VideosSource = q
    @Provides fun clips(q: ChannelQueries): ClipsSource = q
    @Provides fun schedule(q: ChannelQueries): ScheduleSource = q
    @Provides @Singleton fun playbackTokens(gql: GqlClient): PlaybackTokens = PlaybackTokens(gql)
    @Provides @Singleton
    fun vodSource(tokens: PlaybackTokens, http: OkHttpClient, @PlayableCodecs codecs: String): VodSource = VodSource(tokens, http, codecs)
    @Provides fun vodResolver(source: VodSource): VodResolver = source
    @Provides fun recordingSource(q: ChannelQueries): RecordingSource = q
    @Provides fun recordingLookup(source: RecordingSource, vods: VodResolver): RecordingLookup = RecordingFinder(source, vods)
    @Provides fun clipPlayback(gql: GqlClient): ClipPlaybackSource = ClipPlaybackQueries(gql)
    @Provides fun vodComments(gql: GqlClient): VodCommentsSource = VodCommentsQueries(gql)
    @Provides fun points(gql: GqlClient): PointsSource = PointsQueries(gql)
    @Provides fun predictions(gql: GqlClient): PredictionSource = TwitchPredictions(PredictionQueries(gql))
    @Provides @Singleton fun videoQueries(gql: GqlClient, http: OkHttpClient): VideoQueries = VideoQueries(gql, http)
    @Provides fun videoDetails(q: VideoQueries): VideoDetailsSource = q
    @Provides @Singleton fun chapterQueries(gql: GqlClient): ChapterQueries = ChapterQueries(gql)
    @Provides fun chapters(q: ChapterQueries): ChapterSource = q
    @Provides fun viewingHistory(gql: GqlClient): ViewingHistorySource = ViewingHistoryQueries(gql)
    @Provides fun storyboards(q: VideoQueries): StoryboardSource = q

    @Provides @Singleton
    fun streamSource(tokens: PlaybackTokens, http: OkHttpClient, @PlayableCodecs codecs: String): StreamSource = StreamSource(tokens, http, codecs = codecs)

    @Provides fun masterResolver(source: StreamSource): MasterResolver = source
}
