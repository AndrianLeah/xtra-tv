package io.github.andrianleah.xtratv.feature.player

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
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
import io.github.andrianleah.xtratv.core.navigation.leave
import io.github.andrianleah.xtratv.core.navigation.open
import io.github.andrianleah.xtratv.core.navigation.watching
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.clip.ClipScreen
import io.github.andrianleah.xtratv.feature.player.vod.VodScreen

/** Where the player's screen on [entry] leads: a live stream's, a past broadcast's or a clip's. */
internal class PlayerNav(private val navController: NavController, private val entry: NavBackStackEntry) {
    /** The list under the player gives the focus to [login]'s card on return. */
    fun watching(login: String) {
        navController.previousBackStackEntry?.watching(login)
    }

    fun leave() = navController.leave(entry)

    /** Channel from an Info panel: back to the channel page the video was opened from, or else open that page. */
    fun channel(login: String, fromChannel: Boolean) = if (fromChannel) leave() else navController.open(entry, ChannelRoute(login))

    /** Another stream in this one's place: Back leads to the list, not through every stream seen. */
    fun zap(next: PlayerRoute) = navController.open(entry, next) { popUpTo<PlayerRoute> { inclusive = true } }
}

object PlayerEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<PlayerRoute> { entry ->
            val route = entry.toRoute<PlayerRoute>()
            val nav = remember(navController, entry) { PlayerNav(navController, entry) }
            LaunchedEffect(nav) { nav.watching(route.login) }
            PlayerScreen(onLeave = nav::leave, onChannel = { nav.channel(it, route.fromChannel) }, onZap = nav::zap)
        }
        composable<VodRoute> { entry ->
            val nav = remember(navController, entry) { PlayerNav(navController, entry) }
            val fromChannel = entry.toRoute<VodRoute>().fromChannel
            VodScreen(onLeave = nav::leave, onChannel = { nav.channel(it, fromChannel) })
        }
        composable<ClipRoute> { entry ->
            val nav = remember(navController, entry) { PlayerNav(navController, entry) }
            val fromChannel = entry.toRoute<ClipRoute>().fromChannel
            ClipScreen(onLeave = nav::leave, onChannel = { nav.channel(it, fromChannel) })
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
