package io.github.andrianleah.xtratv.feature.settings

import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.open
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.settings.ActionScope

object SettingsEntry : FeatureEntry {
    override val topNavItem = TopNavItem(SettingsRoute, R.string.settings_title, DesignR.drawable.ic_settings, order = 3)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SettingsRoute> { entry ->
            val topLevel = LocalTopNav.current.routes
            val actions = remember(navController, entry, topLevel) { NavActions(navController, entry, topLevel) }
            SettingsScreen(actions)
        }
    }
}

/** What a settings action may do: go somewhere, and with [clearBackStack] leave nothing behind (sign out). */
internal class NavActions(private val navController: NavController, private val entry: NavBackStackEntry, private val topLevel: List<Route>) : ActionScope {
    override fun navigate(route: Route, clearBackStack: Boolean) {
        // An action may end long after its press (the update check): by then another press of it may have opened the screen.
        if (clearBackStack) navController.startOver(route, topLevel) else navController.open(entry, route)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SettingsFeatureModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = SettingsEntry
}
