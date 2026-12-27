package io.github.andrianleah.xtratv

import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import io.github.andrianleah.xtratv.core.accounts.IdentityRefresh
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.designsystem.prepareShapes
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.report.Reports
import io.github.andrianleah.xtratv.feature.report.BeforeAll
import io.github.andrianleah.xtratv.language.AppLocale
import io.github.andrianleah.xtratv.language.languagePrefs
import io.github.andrianleah.xtratv.language.lastLocale
import io.github.andrianleah.xtratv.shell.AwayClock
import io.github.andrianleah.xtratv.shell.Shell
import io.github.andrianleah.xtratv.shell.startRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var reports: Reports

    // Made once the app has its turn (MainActivityTest).
    @Inject lateinit var entries: Lazy<Set<@JvmSuppressWildcards FeatureEntry>>
    @Inject lateinit var people: Lazy<People>
    @Inject lateinit var identities: Lazy<IdentityRefresh>
    @Inject lateinit var language: Lazy<AppLocale>

    private val startAgain = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(away.kept(savedInstanceState))
        val debugRoute = debugRoute()
        val report = reports.waiting && debugRoute == null
        if (!report) begin()
        setContent {
            BeforeAll(reports, wanted = report, lastLocale(languagePrefs(this), deviceLanguage), onApp = ::begin) {
                val people = people.get()
                val language = language.get()
                Shell(
                    entries.get(), start = startRoute(people.all.value), initialRoute = debugRoute, person = people.current, people = people.all, startAgain = startAgain,
                    language = language.locale, deviceLanguage = language.device,
                    // Until here the window has the opening; left there, it would show through every fade between screens.
                    onOpened = { window.setBackgroundDrawableResource(android.R.color.black) },
                    onPage = (application as XtraTvApp).run::page,
                )
            }
        }
    }

    /** What the app does as it starts, beside its screens; after the report of a crash, since it may be what crashed. */
    private fun begin() {
        // Android starts the activity again when the device's language changes.
        language.get().deviceIs(deviceLanguage)
        // Names and pictures as Twitch has them now, and the identity of the person moved over from 0.2.
        val identities = identities.get()
        lifecycleScope.launch { identities.refresh() }
        lifecycleScope.launch(Dispatchers.Default) { prepareShapes() }
    }

    private val deviceLanguage get() = resources.configuration.locales[0]

    override fun onStart() {
        super.onStart()
        if (away.started()) startAgain.tryEmit(Unit)
    }

    override fun onStop() {
        away.stopped()
        super.onStop()
    }

    /**
     * Debug builds only: `adb shell am start ... --es channel <login>` opens a channel directly, and
     * `--es master <usher url>` plays that playlist instead of resolving one, and `--ei forceBreak <seconds>` acts as an
     * ad break with no clean copy that long after the stream starts (ad tests).
     */
    private fun debugRoute(): PlayerRoute? {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return null
        val channel = intent.getStringExtra("channel") ?: return null
        return PlayerRoute(channel, intent.getStringExtra("master"), intent.getIntExtra("forceBreak", -1).takeIf { it >= 0 })
    }

    private companion object {
        /** A new process, and back after half an hour away, run the start rule again (Plan 8). */
        val away = AwayClock { SystemClock.elapsedRealtime() }
    }
}
