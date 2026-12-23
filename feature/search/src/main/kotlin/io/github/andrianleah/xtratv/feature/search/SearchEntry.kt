package io.github.andrianleah.xtratv.feature.search

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.navigation.CategoryRoute
import io.github.andrianleah.xtratv.core.navigation.ChannelRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.SearchAllRoute
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import io.github.andrianleah.xtratv.core.navigation.open
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Search and its Show all page; a channel found opens its page (`feature:channel`), a category its page
 * (`feature:category`) and a video its player (`feature:player`), from either.
 */
object SearchEntry : FeatureEntry {
    override val topNavItem = TopNavItem(SearchRoute, R.string.search_title, DesignR.drawable.ic_search, order = 2)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SearchRoute> { entry ->
            SearchScreen(
                navController.onChannel(entry), navController.onCategory(entry), navController.onVideo(entry),
                onShowAll = { query, group -> navController.open(entry, SearchAllRoute(query, group.name)) },
            )
        }
        composable<SearchAllRoute> { entry ->
            SearchAllScreen(navController.onChannel(entry), navController.onCategory(entry), navController.onVideo(entry))
        }
    }
}

private fun NavController.onChannel(from: NavBackStackEntry) = { login: String -> open(from, ChannelRoute(login)) }

private fun NavController.onCategory(from: NavBackStackEntry) = { category: Category -> open(from, CategoryRoute(category.name, category.displayName)) }

private fun NavController.onVideo(from: NavBackStackEntry) = { video: Video -> open(from, VodRoute(video.id, video.channelLogin)) }

@Module
@InstallIn(SingletonComponent::class)
object SearchModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = SearchEntry
}
