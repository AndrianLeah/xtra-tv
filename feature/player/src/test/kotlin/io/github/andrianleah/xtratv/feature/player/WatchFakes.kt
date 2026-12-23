package io.github.andrianleah.xtratv.feature.player

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import io.github.andrianleah.xtratv.core.accounts.AtStart
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import io.github.andrianleah.xtratv.core.twitch.PointsSource
import io.github.andrianleah.xtratv.core.twitch.TokenProvider
import io.github.andrianleah.xtratv.core.watch.HermesEvent
import io.github.andrianleah.xtratv.core.watch.HermesEvents
import io.github.andrianleah.xtratv.core.watch.HermesTopic
import io.github.andrianleah.xtratv.core.watch.MinuteReporter
import io.github.andrianleah.xtratv.core.watch.MinuteWatched
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionSource
import io.github.andrianleah.xtratv.core.watch.WatchClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertTrue
import java.io.IOException

internal val signedInPerson = Person("p1", twitchId = "7", login = "me", displayName = "Me", pictureUrl = null)

/** The people on the TV, as far as watching needs them: who watches now. */
internal class WatchPeople(person: Person?) : People {
    override val all = MutableStateFlow(listOfNotNull(person))
    override val current = MutableStateFlow(person)
    override val atStart = MutableStateFlow<AtStart>(AtStart.Ask)
    override val lastWatched: String? = null
    override fun upsert(person: Person): Person? = person
    override fun identify(id: String, identity: TwitchIdentity) = Unit
    override fun select(id: String) = Unit
    override fun remove(id: String) = Unit
    override fun setNeedsSignIn(id: String, needs: Boolean) = Unit
    override fun setAtStart(choice: AtStart) = Unit
}

internal class WatchTokens(private val token: String? = "tok") : TokenProvider {
    override suspend fun current(): AuthToken? = token?.let { AuthToken(it, "r", Long.MAX_VALUE) }
    override suspend fun refreshed(refused: AuthToken): AuthToken? = current()
}

/** Hermes as the session sees it: what it asked for, and events the test sends. */
internal class FakeHermes : HermesEvents {
    val requests = mutableListOf<Set<HermesTopic>>()
    val tokens = mutableListOf<String?>()
    val events = MutableSharedFlow<HermesEvent>(extraBufferCapacity = 16)
    var listening = 0

    override fun events(channelId: String, userId: String?, token: String?, topics: Set<HermesTopic>): Flow<HermesEvent> = flow {
        requests += topics
        tokens += token
        listening++
        try {
            events.collect { emit(it) }
        } finally {
            listening--
        }
    }
}

internal class FakeReporter : MinuteReporter {
    val minutes = mutableListOf<MinuteWatched>()
    var forgot = 0
    override suspend fun report(minute: MinuteWatched): Boolean = minutes.add(minute)
    override fun forget() { forgot++ }
}

internal class FakePoints(var available: String? = null, var answer: Int? = 50) : PointsSource {
    val claims = mutableListOf<Pair<String, String>>()
    var asked = 0
    override suspend fun availableClaim(login: String): String? = available.also { asked++ }
    /** While it is up, Twitch is slow to answer a claim. */
    var slow: CompletableDeferred<Unit>? = null
    override suspend fun claim(channelId: String, claimId: String): Int? {
        claims += channelId to claimId
        slow?.await()
        if (claimId == available) available = null
        return answer
    }
}

internal class FakePredictions(var running: Prediction? = null, var fails: Boolean = false) : PredictionSource {
    var asked = 0
    override suspend fun current(login: String): Prediction? {
        asked++
        if (fails) throw IOException("down")
        return running
    }
}

internal val watchedStream = LiveStream("42", "luna", "Luna", null, "title", "Chess", 10, null, null, streamId = "s1", categoryId = "743")

/** Twitch's widest channel name: 25 letters, the most it allows, all capital Ws. */
internal val widestName = "W".repeat(25)

/** Beside the chat, the bottom of the channel's [name] and the top of the title row. */
private fun SemanticsNodeInteractionsProvider.nameBottomAndTitleTop(name: String) =
    onNodeWithText(name).getUnclippedBoundsInRoot().bottom to onNodeWithTag("title-row").getUnclippedBoundsInRoot().top

/** Whether the channel's block stands above the title row: [name]'s bottom at or above the row's top. */
internal fun SemanticsNodeInteractionsProvider.blockIsAboveTheTitle(name: String): Boolean =
    nameBottomAndTitleTop(name).let { (bottom, top) -> bottom <= top }

internal fun SemanticsNodeInteractionsProvider.assertTheBlockIsAboveTheTitle(name: String) {
    val (bottom, top) = nameBottomAndTitleTop(name)
    assertTrue("$name ends at $bottom, the title row starts at $top", bottom <= top)
}

/** The top scrim is composed once, always, and placed only where the title row lies on the video: where it isn't, its node is there but not placed. */
internal fun SemanticsNodeInteractionsProvider.assertTheTopScrimIsNotShown() {
    assertTrue("scrim-top is placed", !onNodeWithTag("scrim-top").fetchSemanticsNode().layoutInfo.isPlaced)
}

/**
 * Whether the one-line [text] is whole: a text with maxLines = 1 reports one line even when it is cut, so whole means the
 * line reaches the string's end and ends inside the text's box (didOverflowWidth compares with the paragraph's constraint, not the box).
 */
internal fun SemanticsNodeInteractionsProvider.assertTheLineIsWhole(text: String) {
    val results = mutableListOf<TextLayoutResult>()
    val _ = onNodeWithText(text).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
    val layout = results.single()
    assertTrue("cut: the line ends at ${layout.getLineEnd(0)} of ${text.length}", layout.getLineEnd(0) == text.length)
    assertTrue("overflows: the line reaches ${layout.getLineRight(0)} of ${layout.size.width} px", layout.getLineRight(0) <= layout.size.width + 0.5f)
}

/** Sessions that report nothing: nobody signed in, no chat. */
internal val quietSessions = WatchSessions { stream, playing, scope -> quietSession(stream, playing, scope) }

internal fun quietSession(stream: LiveStream, playing: () -> Boolean, scope: CoroutineScope) = WatchSession(
    stream, WatchPeople(null), WatchTokens(null), FakeHermes(), FakeReporter(), FakePoints(), FakePredictions(),
    WatchClock(), playing, scope, now = { 0L }, elapsed = { 0L },
)
