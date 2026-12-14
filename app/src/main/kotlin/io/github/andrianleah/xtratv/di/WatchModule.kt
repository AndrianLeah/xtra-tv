package io.github.andrianleah.xtratv.di

import android.util.Log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.twitch.TwitchClientIds
import io.github.andrianleah.xtratv.core.watch.HermesClient
import io.github.andrianleah.xtratv.core.watch.HermesEvents
import io.github.andrianleah.xtratv.core.watch.MinuteReporter
import io.github.andrianleah.xtratv.core.watch.SpadeReporter
import okhttp3.OkHttpClient
import javax.inject.Singleton

/** Twitch's side of watching (Plan 9): Hermes with Xtra TV's own sign-in, and where minutes watched go. */
@Module
@InstallIn(SingletonComponent::class)
object WatchModule {
    @Provides @Singleton
    fun hermes(http: OkHttpClient): HermesEvents = HermesClient(http, TwitchClientIds.TV, log = { Log.i("XtraTvWatch", "hermes $it") })

    /** A new one for each stream: it keeps Twitch's address for one playback session. */
    @Provides
    fun minutes(http: OkHttpClient): MinuteReporter = SpadeReporter(http)
}
