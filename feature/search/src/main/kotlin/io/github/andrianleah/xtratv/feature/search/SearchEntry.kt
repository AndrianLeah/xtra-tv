package io.github.andrianleah.xtratv.feature.search

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import io.github.andrianleah.xtratv.core.navigation.LAST_WATCHED
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

object SearchEntry : FeatureEntry {
    override val topNavItem = TopNavItem(SearchRoute, R.string.search_title, DesignR.drawable.ic_search, order = 2)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SearchRoute> {
            SearchScreen(
                onChannel = { navController.navigate(ChannelRoute(it)) },
                onCategory = { navController.navigate(CategoryRoute(it.name, it.displayName)) },
            )
        }
        composable<CategoryRoute> { entry ->
            val lastWatched by entry.savedStateHandle.getStateFlow<String?>(LAST_WATCHED, null).collectAsStateWithLifecycle()
            CategoryScreen(
                onOpen = { stream, list -> navController.navigate(PlayerRoute(stream.login, zap = ZapList.of(list, stream.login).encode())) },
                lastWatched = lastWatched,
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
