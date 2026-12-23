package io.github.andrianleah.xtratv.feature.browse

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
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR
import io.github.andrianleah.xtratv.core.navigation.BrowseRoute
import io.github.andrianleah.xtratv.core.navigation.CategoryRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.LAST_WATCHED
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.navigation.open

object BrowseEntry : FeatureEntry {
    override val topNavItem = TopNavItem(BrowseRoute, R.string.browse_title, DesignR.drawable.ic_browse, order = 1)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<BrowseRoute> { entry ->
            val lastWatched by entry.savedStateHandle.getStateFlow<String?>(LAST_WATCHED, null).collectAsStateWithLifecycle()
            BrowseScreen(
                onStream = { stream, list -> navController.open(entry, PlayerRoute(stream.login, zap = ZapList.of(list, stream.login).encode())) },
                onCategory = { navController.open(entry, CategoryRoute(it.name, it.displayName)) },
                lastWatched = lastWatched,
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
