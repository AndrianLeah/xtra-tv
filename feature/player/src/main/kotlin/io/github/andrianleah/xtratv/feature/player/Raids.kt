package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.watch.Raid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What a live screen keeps of its channel's raids once the [session] that watches them is gone: it stops when the stream
 * ends, the end screen comes after. Following a raid is the screen's to do.
 */
internal class Raids(private val session: () -> WatchSession?) {
    private val _raided = MutableStateFlow<ZapEntry?>(null)

    /** The raid stayed away from, first on the end screen; null otherwise. */
    val raided: StateFlow<ZapEntry?> = _raided.asStateFlow()

    /** Stay here: the raid shown is not followed, and goes first on this stream's end screen unless it is cancelled. */
    fun stayHere() {
        val session = session() ?: return
        session.stayHere()
        session.stayed.value?.let { _raided.value = it.entry() }
    }

    /**
     * The stream ended, asked before its session stops: under a card going now, the raid to follow at once. Under one
     * still counting it goes first on the end screen; with no card, the raid stayed away from does, unless it was
     * cancelled since. Without a session (offline on opening again) the end screen stays as it was.
     */
    fun streamEnded(): Raid? {
        val session = session() ?: return null
        val card = session.raid.value
        when {
            card == null -> _raided.value = session.stayed.value?.entry()
            card.going -> return card.raid
            else -> _raided.value = card.raid.entry()
        }
        return null
    }

    /** The screen goes while the stream plays: the raid stayed away from is the session's to say, and one called off since is forgotten. */
    fun leaving() {
        session()?.let { _raided.value = it.stayed.value?.entry() }
    }

    /** A broadcast plays: the last one's raid is over. */
    fun forget() {
        _raided.value = null
    }

    private fun Raid.entry() = ZapEntry(targetLogin, targetName, targetPicture, targetCategory, targetViewers)
}
