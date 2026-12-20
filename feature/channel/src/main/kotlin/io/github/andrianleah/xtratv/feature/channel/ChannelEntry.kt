package io.github.andrianleah.xtratv.feature.channel

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.ChannelRoute
import io.github.andrianleah.xtratv.core.navigation.ClipRoute
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.VodRoute

object ChannelEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<ChannelRoute> {
            ChannelScreen(
                onWatchLive = { navController.navigate(PlayerRoute(it, fromChannel = true)) },
                onVideo = { navController.navigate(VodRoute(it.id, it.channelLogin, fromChannel = true)) },
                onClip = { navController.navigate(ClipRoute(it.slug, it.channelLogin, fromChannel = true)) },
            )
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ChannelModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = ChannelEntry
}
