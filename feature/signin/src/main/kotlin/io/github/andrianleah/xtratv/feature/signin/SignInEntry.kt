package io.github.andrianleah.xtratv.feature.signin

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
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.twitch.CurrentUserSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore

object SignInEntry : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<SignInRoute> {
            SignInScreen(onDone = {
                navController.navigate(FollowingRoute) { popUpTo<SignInRoute> { inclusive = true } }
            })
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object SignInModule {
    @Provides @IntoSet
    fun entry(): FeatureEntry = SignInEntry

    @Provides @IntoSet
    fun account(tokens: TokenStore, user: CurrentUserSource): SettingsSection = accountSection(tokens, user)
}
