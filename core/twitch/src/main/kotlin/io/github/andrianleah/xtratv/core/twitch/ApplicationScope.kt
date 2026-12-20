package io.github.andrianleah.xtratv.core.twitch

import javax.inject.Qualifier

/**
 * The [kotlinx.coroutines.CoroutineScope] of the whole app, which lives as long as the process: for work that must finish
 * even when the screen that asked for it goes (a follow or an unfollow). Its job is a supervisor's, so one request that
 * fails does not cancel the others.
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationScope
