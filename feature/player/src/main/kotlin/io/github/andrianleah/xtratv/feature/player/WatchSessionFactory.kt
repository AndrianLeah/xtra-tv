package io.github.andrianleah.xtratv.feature.player

import android.os.SystemClock
import android.util.Log
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.twitch.PointsSource
import io.github.andrianleah.xtratv.core.twitch.PredictionSource
import io.github.andrianleah.xtratv.core.twitch.TokenProvider
import io.github.andrianleah.xtratv.core.watch.HermesEvents
import io.github.andrianleah.xtratv.core.watch.MinuteReporter
import io.github.andrianleah.xtratv.core.watch.RaidWatch
import io.github.andrianleah.xtratv.core.watch.WatchClock
import kotlinx.coroutines.CoroutineScope
import javax.inject.Inject
import javax.inject.Provider

/** The app's watch sessions: the current person's sign-in, a fresh minute reporter and clock for each stream. */
class WatchSessionFactory @Inject constructor(
    private val people: People,
    private val tokens: TokenProvider,
    private val hermes: HermesEvents,
    private val reporters: Provider<MinuteReporter>,
    private val points: PointsSource,
    private val predictions: PredictionSource,
) : WatchSessions {
    override fun create(stream: LiveStream, playing: () -> Boolean, scope: CoroutineScope) = WatchSession(
        stream, people, tokens, hermes, reporters.get(), points, predictions, WatchClock(), playing, scope,
        now = System::currentTimeMillis, elapsed = SystemClock::elapsedRealtime, log = { Log.i("XtraTvWatch", it) }, raids = RaidWatch(scope, System::currentTimeMillis),
    )
}

@Module
@InstallIn(SingletonComponent::class)
interface WatchSessionsModule {
    @Binds
    fun sessions(factory: WatchSessionFactory): WatchSessions
}
