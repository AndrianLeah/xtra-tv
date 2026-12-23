package io.github.andrianleah.xtratv.feature.signin

import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.navigation.leave
import io.github.andrianleah.xtratv.core.navigation.open
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.settings.AppStrings
import io.github.andrianleah.xtratv.core.settings.SettingsSection

/** Where Sign in and "Who's watching?" lead, from the screen on [entry]. */
internal class SignInNav(private val navController: NavController, private val entry: NavBackStackEntry, private val topLevel: List<Route>) {
    /** Someone signed in, or was chosen: their Following, nothing of before behind it. */
    fun enter() = navController.startOver(FollowingRoute, topLevel)

    fun leave() = navController.leave(entry)

    /** The person was removed from the TV: the start rule says who is watching now. */
    fun removed() = navController.startOver(WhoRoute(auto = true), topLevel)

    /** Sign in as the start screen (nobody on the TV) leaves nothing behind; adding a person can go back. */
    fun signIn(route: SignInRoute) = if (route.back) navController.open(entry, route) else navController.startOver(route, topLevel)
}

object SignInEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SignInRoute> { entry ->
            val route = entry.toRoute<SignInRoute>()
            val topLevel = LocalTopNav.current.routes
            val nav = remember(navController, entry, topLevel) { SignInNav(navController, entry, topLevel) }
            SignInScreen(onDone = nav::enter, onBack = if (route.back) nav::leave else null, onRemoved = nav::removed)
        }
        composable<WhoRoute> { entry ->
            val topLevel = LocalTopNav.current.routes
            val nav = remember(navController, entry, topLevel) { SignInNav(navController, entry, topLevel) }
            WhoScreen(onEnter = nav::enter, onSignIn = nav::signIn)
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SignInModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = SignInEntry

    @Provides @IntoSet
    fun account(people: People, strings: AppStrings): SettingsSection = accountSection(people, strings)
}
