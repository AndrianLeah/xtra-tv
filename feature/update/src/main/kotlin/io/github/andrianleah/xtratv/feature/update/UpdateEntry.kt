package io.github.andrianleah.xtratv.feature.update

import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.dialog
import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.AppStartScope
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.UpdateRoute
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.update.InstalledVersion
import io.github.andrianleah.xtratv.core.update.ReleaseDownloader
import io.github.andrianleah.xtratv.core.update.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** The update dialog, and the check when the app starts (unless switched off in Settings → About). */
class UpdateEntry(
    private val checker: UpdateChecker,
    private val store: SettingsStore,
    private val downloader: ReleaseDownloader,
) : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        dialog<UpdateRoute>(dialogProperties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            UpdateDialog(onClose = { navController.popBackStack() })
        }
    }

    override suspend fun AppStartScope.onAppStart() {
        withContext(Dispatchers.IO) { downloader.clean() }
        if (!store.flow(UpdateSettings.auto).first()) return
        checker.check()
        if (checker.offered() != null) offer(UpdateRoute)
    }
}

@Module
@InstallIn(SingletonComponent::class)
object UpdateFeatureModule {
    @Provides @IntoSet
    fun entry(checker: UpdateChecker, store: SettingsStore, downloader: ReleaseDownloader): FeatureEntry = UpdateEntry(checker, store, downloader)

    @Provides @IntoSet
    fun about(@ApplicationContext context: Context, checker: UpdateChecker, installed: InstalledVersion): SettingsSection =
        aboutSection(context, checker, installed)
}
