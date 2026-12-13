package io.github.andrianleah.xtratv.feature.settings

import androidx.compose.runtime.remember
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.SettingsRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

object SettingsEntry : FeatureEntry {
    override val topNavItem = TopNavItem(SettingsRoute, R.string.settings_title, DesignR.drawable.ic_settings, order = 3)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SettingsRoute> {
            val actions = remember(navController) { NavActions(navController) }
            SettingsScreen(actions)
        }
    }
}

/** What a settings action may do: go somewhere, and with [clearBackStack] leave nothing behind (sign out). */
internal class NavActions(private val navController: NavController) : ActionScope {
    override fun navigate(route: Any, clearBackStack: Boolean) {
        navController.navigate(route) {
            if (clearBackStack) popUpTo(navController.graph.id) { inclusive = true }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SettingsFeatureModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = SettingsEntry
}
