package io.github.andrianleah.xtratv.feature.search

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.CategoryRoute
import io.github.andrianleah.xtratv.core.navigation.ChannelRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.SearchAllRoute
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** Search; a category found opens its page, which `feature:category` registers, and a video its player (`feature:player`). */
object SearchEntry : FeatureEntry {
    override val topNavItem = TopNavItem(SearchRoute, R.string.search_title, DesignR.drawable.ic_search, order = 2)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SearchRoute> {
            SearchScreen(
                onChannel = { navController.navigate(ChannelRoute(it)) },
                onCategory = { navController.navigate(CategoryRoute(it.name, it.displayName)) },
                onVideo = { navController.navigate(VodRoute(it.id, it.channelLogin)) },
                onShowAll = { query, group -> navController.navigate(SearchAllRoute(query, group)) },
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SearchModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = SearchEntry
}
