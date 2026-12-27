package io.github.andrianleah.xtratv.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.andrianleah.xtratv.XtraTvApp
import io.github.andrianleah.xtratv.core.report.Reports
import io.github.andrianleah.xtratv.core.report.reportsOf
import javax.inject.Singleton

/** Reports of crashes, of which the app itself has written down what it could since before Hilt was there. */
@Module
@InstallIn(SingletonComponent::class)
object ReportModule {
    @Provides @Singleton
    fun reports(@ApplicationContext context: Context): Reports = reportsOf(context, (context as XtraTvApp).run, versionNameOf(context))
}
