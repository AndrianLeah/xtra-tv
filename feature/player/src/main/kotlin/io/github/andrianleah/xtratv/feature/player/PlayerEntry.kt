package io.github.andrianleah.xtratv.feature.player

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.core.navigation.ChannelRoute
import io.github.andrianleah.xtratv.core.navigation.ClipRoute
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.feature.player.clip.ClipScreen
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import io.github.andrianleah.xtratv.feature.player.vod.VodScreen

object PlayerEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<PlayerRoute> {
            PlayerScreen(onLeave = { navController.popBackStack() }, onChannel = { navController.navigate(ChannelRoute(it)) })
        }
        composable<VodRoute> {
            VodScreen(onLeave = { navController.popBackStack() }, onChannel = { navController.navigate(ChannelRoute(it)) })
        }
        composable<ClipRoute> {
            ClipScreen(onLeave = { navController.popBackStack() }, onChannel = { navController.navigate(ChannelRoute(it)) })
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object PlayerFeatureModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = PlayerEntry

    @Provides @IntoSet
    fun chatSection(): SettingsSection = ChatSettings.section
}
