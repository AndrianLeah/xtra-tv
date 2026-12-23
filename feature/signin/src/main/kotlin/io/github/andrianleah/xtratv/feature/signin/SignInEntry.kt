package io.github.andrianleah.xtratv.feature.signin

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
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.navigation.leave
import io.github.andrianleah.xtratv.core.navigation.open
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.settings.AppStrings
import io.github.andrianleah.xtratv.core.settings.SettingsSection

object SignInEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SignInRoute> { entry ->
            val route = entry.toRoute<SignInRoute>()
            val topLevel = LocalTopNav.current.routes
            SignInScreen(
                // The person who signed in is now the one watching: their Following, nothing of before behind it.
                onDone = { navController.startOver(FollowingRoute, topLevel) },
                onBack = if (route.back) ({ navController.leave(entry) }) else null,
                onRemoved = { navController.startOver(WhoRoute(auto = true), topLevel) },
            )
        }
        composable<WhoRoute> { entry ->
            val topLevel = LocalTopNav.current.routes
            WhoScreen(
                onEnter = { navController.startOver(FollowingRoute, topLevel) },
                onSignIn = { route ->
                    // Sign in as the start screen (nobody on the TV) leaves nothing behind; adding a person can go back.
                    if (route.back) navController.open(entry, route) else navController.startOver(route, topLevel)
                },
            )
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
