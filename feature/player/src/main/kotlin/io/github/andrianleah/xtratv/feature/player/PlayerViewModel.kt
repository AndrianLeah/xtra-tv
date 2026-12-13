package io.github.andrianleah.xtratv.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.ChatLine
import io.github.andrianleah.xtratv.core.chat.ChatSession
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.chat.ChatStyle
import io.github.andrianleah.xtratv.core.chat.AllEmoteSources
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface PlayerState {
    data object Opening : PlayerState
    data class Playing(val info: LiveStream?) : PlayerState
    data class Offline(val login: String) : PlayerState
    data object Failed : PlayerState
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val resolver: MasterResolver,
    private val streamInfo: StreamInfoSource,
    private val player: LiveStreamPlayer,
    private val settings: SettingsStore,
    chatSource: ChatEventSource,
    emoteCatalog: EmoteCatalog,
    badges: BadgeSource,
) : ViewModel() {
    private val chat = ChatSession(chatSource, emoteCatalog, badges, viewModelScope)
    val chatLines: StateFlow<List<ChatLine>> get() = chat.lines
    val chatPosition: StateFlow<ChatPosition> = settings.flow(ChatSettings.position).stateIn(viewModelScope, SharingStarted.Eagerly, ChatSettings.position.default)
    val chatShown: StateFlow<Boolean> = settings.flow(ChatSettings.shown).stateIn(viewModelScope, SharingStarted.Eagerly, ChatSettings.shown.default)
    val chatStyle: StateFlow<ChatStyle> = ChatStyle.from(settings).stateIn(viewModelScope, SharingStarted.Eagerly, ChatStyle())

    /** The emote services the chat draws: none with Emotes off, else Twitch's own plus each service switched on. */
    val emoteSources: StateFlow<Set<EmoteSource>> = combine(
        settings.flow(ChatSettings.emotes), settings.flow(ChatSettings.sevenTv), settings.flow(ChatSettings.bttv), settings.flow(ChatSettings.ffz),
    ) { emotes, sevenTv, bttv, ffz ->
        if (!emotes) emptySet() else buildSet {
            add(EmoteSource.Twitch)
            if (sevenTv) add(EmoteSource.SevenTv)
            if (bttv) add(EmoteSource.Bttv)
            if (ffz) add(EmoteSource.Ffz)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AllEmoteSources)

    /** The chat options, which the player's Chat panel edits in place. */
    val settingsStore: SettingsStore get() = settings

    val login: String = checkNotNull(saved["login"]) { "PlayerRoute without a login" }
    private var debugMaster: String? = saved["master"]

    private val _state = MutableStateFlow<PlayerState>(PlayerState.Opening)
    val state: StateFlow<PlayerState> = _state.asStateFlow()
    val adState: StateFlow<AdState> get() = player.adState
    val qualities: StateFlow<List<Quality>> get() = player.qualities
    val mediaPlayer get() = player.mediaPlayer

    private val _selected = MutableStateFlow<Quality?>(null)
    val selectedQuality: StateFlow<Quality?> = _selected.asStateFlow()

    private var job: Job? = null
    private var recoveries = 0

    init {
        viewModelScope.launch { emoteSources.collect { chat.setEmoteSources(it) } }
    }

    init {
        open()
        viewModelScope.launch { player.ended.collect { recover() } }
    }

    /** Opens the channel: a fresh token and the live edge. */
    fun open() {
        job?.cancel()
        recoveries = 0
        _state.value = PlayerState.Opening
        job = viewModelScope.launch {
            val details = async { runCatching { streamInfo.streamInfo(login) }.getOrNull() }
            // Debug builds can pass a playlist (ad tests); it is used once, then the channel resolves normally.
            val url = debugMaster?.also { debugMaster = null } ?: when (val result = resolver.resolve(login)) {
                is MasterResult.Ready -> result.url
                MasterResult.Offline -> return@launch run { details.cancel(); _state.value = PlayerState.Offline(login) }
                is MasterResult.Failed -> return@launch run { details.cancel(); _state.value = PlayerState.Failed }
            }
            // The app has one player: apply this screen's choice (Auto at first), never the last channel's.
            player.selectQuality(_selected.value)
            player.play(login, url)
            _state.value = PlayerState.Playing(null)
            val info = details.await()
            _state.value = PlayerState.Playing(info)
            // The emote services know channels by id, which the stream details carry.
            info?.userId?.takeIf { it.isNotBlank() }?.let { chat.open(login, it) }
        }
    }

    fun stop() {
        job?.cancel()
        chat.close()
        player.stop()
    }

    fun selectQuality(quality: Quality?) {
        _selected.value = quality
        player.selectQuality(quality)
    }

    /** The stream ended or stopped loading: still live means a fresh playlist, otherwise it is offline. */
    private suspend fun recover() {
        val playing = _state.value as? PlayerState.Playing ?: return
        if (++recoveries > MAX_RECOVERIES) return run { _state.value = PlayerState.Failed }
        when (val result = resolver.resolve(login)) {
            is MasterResult.Ready -> player.play(login, result.url).also { _state.value = playing }
            MasterResult.Offline -> _state.value = PlayerState.Offline(login)
            is MasterResult.Failed -> _state.value = PlayerState.Failed
        }
    }

    private companion object {
        const val MAX_RECOVERIES = 3
    }
}
