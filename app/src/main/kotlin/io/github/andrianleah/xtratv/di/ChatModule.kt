package io.github.andrianleah.xtratv.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.chat.BttvProvider
import io.github.andrianleah.xtratv.core.chat.ChatConnection
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.ChatHistorySource
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.chat.EmoteProvider
import io.github.andrianleah.xtratv.core.chat.FfzProvider
import io.github.andrianleah.xtratv.core.chat.RecentMessages
import io.github.andrianleah.xtratv.core.chat.SevenTvProvider
import io.github.andrianleah.xtratv.core.twitch.BadgeQueries
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.GqlClient
import okhttp3.OkHttpClient
import javax.inject.Singleton

/**
 * Chat: the anonymous IRC connection, the last messages from recent-messages, and the emote services. A new one is one
 * more `@IntoSet` here, and the rest `EmoteProvider` says.
 */
@Module
@InstallIn(SingletonComponent::class)
object ChatModule {
    @Provides @Singleton
    fun chatSource(http: OkHttpClient): ChatEventSource = ChatConnection(http)

    /** The plain client, which carries no token: the account's never goes to recent-messages. */
    @Provides
    fun chatHistory(http: OkHttpClient): ChatHistorySource = RecentMessages(http)

    @Provides @IntoSet
    fun sevenTv(http: OkHttpClient): EmoteProvider = SevenTvProvider(http)

    @Provides @IntoSet
    fun bttv(http: OkHttpClient): EmoteProvider = BttvProvider(http)

    @Provides @IntoSet
    fun ffz(http: OkHttpClient): EmoteProvider = FfzProvider(http)

    @Provides @Singleton
    fun catalog(providers: Set<@JvmSuppressWildcards EmoteProvider>): EmoteCatalog = EmoteCatalog(providers)

    @Provides
    fun badges(gql: GqlClient): BadgeSource = BadgeQueries(gql)
}
