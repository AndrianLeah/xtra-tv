package io.github.andrianleah.xtratv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.media3.common.util.UnstableApi
import io.github.andrianleah.xtratv.core.player.LivePlayer
import io.github.andrianleah.xtratv.debug.AppGraph
import io.github.andrianleah.xtratv.debug.DebugScreen

@UnstableApi
class MainActivity : ComponentActivity() {
    private lateinit var player: LivePlayer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = AppGraph(applicationContext)
        player = LivePlayer(applicationContext, graph.http, graph.candidates)
        // `adb shell am start ... --es channel <login>` opens a channel directly, without signing in.
        // Adding `--es master <usher url>` plays that playlist instead of resolving one: an ad test can
        // pass a playlist fetched elsewhere while it carries an ad.
        val startChannel = intent.getStringExtra("channel")
        val startMaster = intent.getStringExtra("master")
        setContent { DebugScreen(graph, player, startChannel, startMaster) }
    }

    override fun onDestroy() {
        player.release()
        super.onDestroy()
    }
}
