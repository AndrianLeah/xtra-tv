package io.github.andrianleah.xtratv.debug

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.player.LivePlayer
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.PollResult
import kotlinx.coroutines.delay

private sealed interface Screen {
    data object Loading : Screen
    data class SignIn(val code: DeviceCode?) : Screen
    data class Following(val streams: List<LiveStream>) : Screen
    data class Playing(val channel: String) : Screen
    data class Message(val text: String) : Screen
}

private val Text = Color(0xFFEDEDF0)
private val Muted = Color(0xFF8E8E96)

/** Throwaway screen for Plan 1: proves sign-in, the followed list and ad-free playback with the remote. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun DebugScreen(graph: AppGraph, player: LivePlayer, startChannel: String?, startMaster: String? = null) {
    var screen by remember { mutableStateOf<Screen>(if (startChannel != null) Screen.Playing(startChannel) else Screen.Loading) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when (val current = screen) {
            Screen.Loading -> LaunchedEffect(Unit) {
                screen = if (graph.tokens.current() == null) Screen.SignIn(null) else loadFollowing(graph)
            }
            is Screen.SignIn -> SignIn(current.code)
            is Screen.Following -> Following(current.streams) { screen = Screen.Playing(it.login) }
            is Screen.Playing -> Playing(graph, player, current.channel, startMaster.takeIf { current.channel == startChannel }) {
                player.player.stop()
                screen = Screen.Loading
            }
            is Screen.Message -> Centered(current.text)
        }
    }
    val signIn = screen as? Screen.SignIn
    if (signIn != null) LaunchedEffect(signIn.code == null) {
        val code = signIn.code ?: runCatching { graph.auth.start() }.getOrElse {
            screen = Screen.Message("Sign-in failed: ${it.message}")
            return@LaunchedEffect
        }.also { screen = Screen.SignIn(it) }
        var interval = code.intervalSec * 1_000L
        while (true) {
            delay(interval)
            when (val result = runCatching { graph.auth.poll(code) }.getOrElse { PollResult.Pending }) {
                PollResult.Pending -> Unit
                PollResult.SlowDown -> interval += 5_000
                PollResult.Expired, PollResult.Denied -> { screen = Screen.SignIn(null); return@LaunchedEffect }
                is PollResult.Success -> { graph.tokens.save(result.token); screen = loadFollowing(graph); return@LaunchedEffect }
            }
        }
    }
}

private suspend fun loadFollowing(graph: AppGraph): Screen = runCatching { graph.gql.followedLive() }
    .fold({ Screen.Following(it) }, { Screen.Message("Could not load followed channels: ${it.message}") })

@Composable
private fun Centered(text: String) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(text, color = Text, fontSize = 28.sp)
}

@Composable
private fun SignIn(code: DeviceCode?) = Column(Modifier.fillMaxSize().padding(96.dp)) {
    Text("Sign in to Twitch", color = Text, fontSize = 48.sp)
    Text("On your phone, open twitch.tv/activate and enter:", color = Muted, fontSize = 26.sp, modifier = Modifier.padding(top = 24.dp))
    Text(code?.userCode ?: "…", color = Color(0xFFF2E9FF), fontSize = 96.sp, modifier = Modifier.padding(top = 24.dp))
}

@Composable
private fun Following(streams: List<LiveStream>, onOpen: (LiveStream) -> Unit) {
    val first = remember { FocusRequester() }
    Column(Modifier.fillMaxSize().padding(horizontal = 96.dp, vertical = 48.dp)) {
        Text("Following · ${streams.size} live", color = Text, fontSize = 40.sp)
        LazyColumn(Modifier.padding(top = 24.dp)) {
            items(streams, key = { it.login }) { stream ->
                var focused by remember { mutableStateOf(false) }
                Text(
                    "${stream.displayName}  ·  ${stream.category.orEmpty()}  ·  ${stream.viewers}",
                    color = if (focused) Color(0xFF111113) else Text,
                    fontSize = 26.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (stream == streams.first()) Modifier.focusRequester(first) else Modifier)
                        .onFocusChanged { focused = it.isFocused }
                        .background(if (focused) Text else Color.Transparent, RoundedCornerShape(24.dp))
                        .clickable { onOpen(stream) }
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }
    }
    LaunchedEffect(streams) { if (streams.isNotEmpty()) runCatching { first.requestFocus() } }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun Playing(graph: AppGraph, player: LivePlayer, channel: String, master: String?, onBack: () -> Unit) {
    var status by remember { mutableStateOf("Opening $channel…") }
    val adState by player.adState.collectAsState()
    BackHandler(onBack = onBack)
    // Without it the TV's screen-off timeout (5 min on the Shield) blanks a stream nobody touches. Set on the
    // attached root view: keepScreenOn on the PlayerView, set before it is attached, never reaches the window.
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // Leaving the screen (sleep, Home, another app) stops the stream: a running player keeps downloading and holds
    // a wake lock while the TV sleeps. Coming back opens the channel again, at the live edge with a fresh token.
    var session by remember { mutableIntStateOf(0) }
    var stopped by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) {
        if (stopped) {
            stopped = false
            session++
        }
        onStopOrDispose {
            player.player.stop()
            stopped = true
        }
    }
    LaunchedEffect(channel, session) {
        status = "Opening $channel…"
        if (master != null && session == 0) {
            player.play(channel, master)
            status = ""
            return@LaunchedEffect
        }
        status = when (val result = graph.streams.resolve(channel)) {
            is MasterResult.Ready -> { player.play(channel, result.url); "" }
            MasterResult.Offline -> "$channel is offline"
            is MasterResult.Failed -> "Could not open $channel: ${result.error.message}"
        }
    }
    AndroidView(
        factory = { context -> PlayerView(context).apply { useController = false; this.player = player.player } },
        modifier = Modifier.fillMaxSize(),
    )
    Text(
        listOf(channel, adState.toString(), status).filter { it.isNotEmpty() }.joinToString("  ·  "),
        color = Text,
        fontSize = 20.sp,
        modifier = Modifier.padding(32.dp).background(Color(0xCC000000), RoundedCornerShape(12.dp)).padding(12.dp),
    )
}
