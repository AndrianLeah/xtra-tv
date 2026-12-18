package io.github.andrianleah.xtratv.feature.search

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
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/**
 * Search and its Show all page; a channel found opens its page (`feature:channel`), a category its page
 * (`feature:category`) and a video its player (`feature:player`), from either.
 */
object SearchEntry : FeatureEntry {
    override val topNavItem = TopNavItem(SearchRoute, R.string.search_title, DesignR.drawable.ic_search, order = 2)

    override fun NavGraphBuilder.register(navController: NavController) {
        val onChannel = { login: String -> navController.navigate(ChannelRoute(login)) }
        val onCategory = { category: Category -> navController.navigate(CategoryRoute(category.name, category.displayName)) }
        val onVideo = { video: Video -> navController.navigate(VodRoute(video.id, video.channelLogin)) }
        composable<SearchRoute> {
            SearchScreen(onChannel, onCategory, onVideo, onShowAll = { query, group -> navController.navigate(SearchAllRoute(query, group.name)) })
        }
        composable<SearchAllRoute> { SearchAllScreen(onChannel, onCategory, onVideo) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SearchModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = SearchEntry
}
