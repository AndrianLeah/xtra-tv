package io.github.andrianleah.xtratv.feature.report

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.ReportRoute
import io.github.andrianleah.xtratv.core.navigation.leave
import io.github.andrianleah.xtratv.core.report.Reports

/** "Report a problem", from Settings → About. After a crash the same page comes by itself ([BeforeAll]). */
class ReportEntry(private val reports: Reports) : FeatureEntry {
    override fun NavGraphBuilder.register(navController: NavController) {
        composable<ReportRoute> { entry -> FromSettings(reports, onLeave = { navController.leave(entry) }) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ReportFeatureModule {
    @Provides @IntoSet
    fun entry(reports: Reports): FeatureEntry = ReportEntry(reports)
}
