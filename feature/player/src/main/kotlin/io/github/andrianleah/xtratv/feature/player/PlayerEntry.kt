package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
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
import io.github.andrianleah.xtratv.core.navigation.LAST_WATCHED
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.leave
import io.github.andrianleah.xtratv.core.navigation.open
import io.github.andrianleah.xtratv.feature.player.clip.ClipScreen
import io.github.andrianleah.xtratv.core.navigation.VodRoute
import io.github.andrianleah.xtratv.feature.player.vod.VodScreen

/** Channel from an Info panel: back to the channel page the video was opened from, or else open that page. */
internal fun openChannel(fromChannel: Boolean, back: () -> Unit, open: () -> Unit) = if (fromChannel) back() else open()

object PlayerEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<PlayerRoute> { entry ->
            val route = entry.toRoute<PlayerRoute>()
            val login = route.login
            // The list it came from gives the focus to this stream's card on return.
            LaunchedEffect(entry) { navController.previousBackStackEntry?.savedStateHandle?.set(LAST_WATCHED, login) }
            PlayerScreen(
                onLeave = { navController.leave(entry) },
                onChannel = { channel -> openChannel(route.fromChannel, { navController.leave(entry) }, { navController.open(entry, ChannelRoute(channel)) }) },
                // In this screen's place: Back leads to the list, not through every stream seen.
                onZap = { next -> navController.open(entry, next) { popUpTo<PlayerRoute> { inclusive = true } } },
            )
        }
        composable<VodRoute> { entry ->
            val fromChannel = entry.toRoute<VodRoute>().fromChannel
            VodScreen(
                onLeave = { navController.leave(entry) },
                onChannel = { login -> openChannel(fromChannel, { navController.leave(entry) }, { navController.open(entry, ChannelRoute(login)) }) },
            )
        }
        composable<ClipRoute> { entry ->
            val fromChannel = entry.toRoute<ClipRoute>().fromChannel
            ClipScreen(
                onLeave = { navController.leave(entry) },
                onChannel = { login -> openChannel(fromChannel, { navController.leave(entry) }, { navController.open(entry, ChannelRoute(login)) }) },
            )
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
