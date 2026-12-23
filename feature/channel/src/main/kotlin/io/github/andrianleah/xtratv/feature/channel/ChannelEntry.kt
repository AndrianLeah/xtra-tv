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
import io.github.andrianleah.xtratv.core.navigation.open

object ChannelEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<ChannelRoute> { entry ->
            ChannelScreen(
                onWatchLive = { navController.open(entry, PlayerRoute(it, fromChannel = true)) },
                onVideo = { navController.open(entry, VodRoute(it.id, it.channelLogin, fromChannel = true)) },
                onClip = { navController.open(entry, ClipRoute(it.slug, it.channelLogin, fromChannel = true)) },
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
