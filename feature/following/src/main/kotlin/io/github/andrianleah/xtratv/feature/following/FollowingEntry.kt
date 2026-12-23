package io.github.andrianleah.xtratv.feature.following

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
import io.github.andrianleah.xtratv.core.navigation.ChannelRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LAST_WATCHED
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.navigation.open

object FollowingEntry : FeatureEntry {
    override val topNavItem = TopNavItem(FollowingRoute, R.string.following_title, DesignR.drawable.ic_following, order = 0)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<FollowingRoute> { entry ->
            val lastWatched by entry.savedStateHandle.getStateFlow<String?>(LAST_WATCHED, null).collectAsStateWithLifecycle()
            FollowingScreen(
                onOpen = { stream, list -> navController.open(entry, PlayerRoute(stream.login, zap = ZapList.of(list, stream.login).encode())) },
                onSignedOut = { navController.open(entry, SignInRoute()) { popUpTo<FollowingRoute> { inclusive = true } } },
                onChannel = { login -> navController.open(entry, ChannelRoute(login)) },
                onVideo = { video -> navController.open(entry, VodRoute(video.id, video.channelLogin)) },
                lastWatched = lastWatched,
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object FollowingModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = FollowingEntry
}
