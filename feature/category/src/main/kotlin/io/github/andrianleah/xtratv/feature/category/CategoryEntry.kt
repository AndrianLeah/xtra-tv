package io.github.andrianleah.xtratv.feature.category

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
import io.github.andrianleah.xtratv.core.navigation.ClipRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.LAST_WATCHED
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.navigation.open

/** A category's page, opened from Browse and Search: a stream in the player with Live as its list, a video, a clip. */
object CategoryEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<CategoryRoute> { entry ->
            val lastWatched by entry.savedStateHandle.getStateFlow<String?>(LAST_WATCHED, null).collectAsStateWithLifecycle()
            CategoryScreen(
                onStream = { stream, list -> navController.open(entry, PlayerRoute(stream.login, zap = ZapList.of(list, stream.login).encode())) },
                onVideo = { navController.open(entry, VodRoute(it.id, it.channelLogin)) },
                onClip = { navController.open(entry, ClipRoute(it.slug, it.channelLogin)) },
                lastWatched = lastWatched,
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object CategoryModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = CategoryEntry
}
