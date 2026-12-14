package io.github.andrianleah.xtratv.feature.following

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.TopNavItem
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

object FollowingEntry : FeatureEntry {
    override val topNavItem = TopNavItem(FollowingRoute, R.string.following_title, DesignR.drawable.ic_following, order = 0)

    override fun NavGraphBuilder.register(navController: NavController) {
        composable<FollowingRoute> {
            FollowingScreen(
                onOpen = { navController.navigate(PlayerRoute(it)) },
                onSignedOut = { navController.navigate(SignInRoute()) { popUpTo<FollowingRoute> { inclusive = true } } },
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
