package io.github.andrianleah.xtratv.feature.browse

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.BrowseRoute
import io.github.andrianleah.xtratv.core.navigation.CategoryRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

object BrowseEntry : FeatureEntry {
    override val topNavItem = TopNavItem(BrowseRoute, R.string.browse_title, DesignR.drawable.ic_browse, order = 1)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<BrowseRoute> {
            BrowseScreen(
                onStream = { navController.navigate(PlayerRoute(it)) },
                onCategory = { navController.navigate(CategoryRoute(it.name, it.displayName)) },
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object BrowseModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = BrowseEntry
}
