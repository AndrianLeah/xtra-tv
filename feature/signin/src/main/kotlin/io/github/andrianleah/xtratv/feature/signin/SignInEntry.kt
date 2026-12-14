package io.github.andrianleah.xtratv.feature.signin

import android.content.Context
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.settings.SettingsSection

object SignInEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SignInRoute> { entry ->
            val route = entry.toRoute<SignInRoute>()
            val topLevel = LocalTopNav.current.items.map { it.route }
            SignInScreen(
                // The person who signed in is now the one watching: their Following, nothing of before behind it.
                onDone = { navController.startOver(FollowingRoute, topLevel) },
                onBack = if (route.back) ({ navController.popBackStack() }) else null,
                onRemoved = { navController.startOver(WhoRoute(auto = true), topLevel) },
            )
        }
        composable<WhoRoute> {
            val topLevel = LocalTopNav.current.items.map { it.route }
            WhoScreen(
                onEnter = { navController.startOver(FollowingRoute, topLevel) },
                onSignIn = { route ->
                    navController.navigate(route) {
                        // Sign in as the start screen (nobody on the TV) leaves nothing behind; adding a person can go back.
                        if (!route.back) popUpTo(navController.graph.id) { inclusive = true }
                    }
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
    fun account(people: People, @ApplicationContext context: Context): SettingsSection =
        accountSection(people) { id, args -> context.getString(id, *args) }
}
