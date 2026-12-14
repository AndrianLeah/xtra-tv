package io.github.andrianleah.xtratv.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.auth.PrefsPersonTokens
import io.github.andrianleah.xtratv.core.accounts.AccountAdder
import io.github.andrianleah.xtratv.core.accounts.CurrentTokens
import io.github.andrianleah.xtratv.core.accounts.IdentityRefresh
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.PeopleAdder
import io.github.andrianleah.xtratv.core.accounts.PersonTokens
import io.github.andrianleah.xtratv.core.accounts.PrefsPeople
import io.github.andrianleah.xtratv.core.accounts.newPersonId
import io.github.andrianleah.xtratv.core.twitch.DeviceCodeAuth
import io.github.andrianleah.xtratv.core.twitch.IdentitySource
import io.github.andrianleah.xtratv.people.LegacyMove
import javax.inject.Provider
import javax.inject.Singleton

/** The people on this TV (Plan 8): the list, each person's sign-in, adding a person, the move from 0.2. */
@Module
@InstallIn(SingletonComponent::class)
object PeopleModule {
    /** The list; the first time, today's sign-in moves into it before anything reads the files it moves. */
    @Provides @Singleton
    fun people(@ApplicationContext context: Context, tokens: Provider<PersonTokens>): People =
        PrefsPeople(context.getSharedPreferences("xtratv_people", Context.MODE_PRIVATE)) { id -> tokens.get().delete(id) }
            .also { LegacyMove(context, it, ::newPersonId).run() }

    @Provides @Singleton
    fun personTokens(@ApplicationContext context: Context, auth: DeviceCodeAuth, people: Provider<People>): PersonTokens =
        PrefsPersonTokens(context, auth::refresh) { people.get() }

    @Provides @Singleton
    fun currentTokens(people: People, tokens: PersonTokens): CurrentTokens = CurrentTokens(people, tokens)

    @Provides
    fun adder(identity: IdentitySource, people: People, tokens: PersonTokens): AccountAdder = PeopleAdder(identity, people, tokens)

    @Provides
    fun identityRefresh(people: People, tokens: PersonTokens, identity: IdentitySource): IdentityRefresh = IdentityRefresh(people, tokens, identity)
}
