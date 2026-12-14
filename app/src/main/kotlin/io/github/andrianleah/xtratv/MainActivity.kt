package io.github.andrianleah.xtratv

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dagger.hilt.android.AndroidEntryPoint
import io.github.andrianleah.xtratv.core.navigation.FeatureEntry
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import io.github.andrianleah.xtratv.shell.Shell
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var entries: Set<@JvmSuppressWildcards FeatureEntry>
    @Inject lateinit var tokens: TokenStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Shell(entries, signedIn = tokens.signedIn(), initialRoute = debugRoute()) }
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
}
