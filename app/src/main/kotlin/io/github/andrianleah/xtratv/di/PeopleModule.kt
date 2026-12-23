package io.github.andrianleah.xtratv.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.core.accounts.AccountAdder
import io.github.andrianleah.xtratv.core.accounts.CurrentTokens
import io.github.andrianleah.xtratv.core.accounts.IdentityRefresh
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.PeopleAdder
import io.github.andrianleah.xtratv.core.accounts.PersonTokens
import io.github.andrianleah.xtratv.core.accounts.PrefsPeople
import io.github.andrianleah.xtratv.core.accounts.PrefsPersonTokens
import io.github.andrianleah.xtratv.core.accounts.newPersonId
import io.github.andrianleah.xtratv.core.twitch.ApplicationScope
import io.github.andrianleah.xtratv.core.twitch.DeviceCodeAuth
import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import io.github.andrianleah.xtratv.people.LegacyMove
import io.github.andrianleah.xtratv.people.PersonData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okio.Path.Companion.toOkioPath
import javax.inject.Provider
import javax.inject.Singleton

/** The people on this TV (Plan 8): the list, each person's sign-in, adding a person, the move from 0.2. */
@Module
@InstallIn(SingletonComponent::class)
object PeopleModule {
    /** The list; the first time, today's sign-in moves into it before anything reads the files it moves. */
    @Provides @Singleton
    fun people(@ApplicationContext context: Context, tokens: Provider<PersonTokens>, data: Provider<PersonData>): People =
        PrefsPeople(context.getSharedPreferences("xtratv_people", Context.MODE_PRIVATE)) { id ->
            data.get().delete(id)
            tokens.get().delete(id)
        }
            .also { LegacyMove(context, it, ::newPersonId).run() }

    /** Only the current person's settings and resume points are open, in `files/datastore/people/<id>/`. */
    @Provides @Singleton
    fun personData(@ApplicationContext context: Context, people: People): PersonData =
        PersonData(context.filesDir.toOkioPath() / "datastore" / "people", people.current, CoroutineScope(SupervisorJob() + Dispatchers.IO))

    /** Taking someone off the TV has Twitch cancel their sign-in: that request outlives the screen, so it is the app's. */
    @Provides @Singleton
    fun personTokens(
        @ApplicationContext context: Context, auth: DeviceCodeAuth, @ApplicationScope requests: CoroutineScope, people: Provider<People>,
    ): PersonTokens = PrefsPersonTokens(context, auth::refresh, auth::revoke, requests) { people.get() }

    @Provides @Singleton
    fun currentTokens(people: People, tokens: PersonTokens): CurrentTokens = CurrentTokens(people, tokens)

    @Provides
    fun adder(identity: IdentitySource, people: People, tokens: PersonTokens): AccountAdder = PeopleAdder(identity, people, tokens)

    @Provides
    fun identityRefresh(people: People, tokens: PersonTokens, identity: IdentitySource): IdentityRefresh = IdentityRefresh(people, tokens, identity)
}
