package io.github.andrianleah.xtratv.feature.signin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.accounts.AccountAdder
import io.github.andrianleah.xtratv.core.accounts.AddResult
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.twitch.DeviceSignIn
import io.github.andrianleah.xtratv.core.twitch.PollResult
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

sealed interface SignInState {
    data object Requesting : SignInState

    /** [unreachable]: Twitch has not answered for a while; the asking goes on. */
    data class Showing(val code: DeviceCode, val expiresAtEpochSec: Long, val unreachable: Boolean = false) : SignInState

    data class Expired(val code: DeviceCode) : SignInState

    data class Failed(val why: SignInProblem) : SignInState

    data object Done : SignInState
}

/** Why a sign-in stopped: each says something else to do. */
enum class SignInProblem {
    /** Twitch gave no code: the network, most likely. */
    NoCode,

    /** Refused on the phone, or by Twitch: with a new code it starts over. */
    Refused,

    /** Signed in, but the TV has room for no one more. */
    Full,
}

/** "29:41": minutes and seconds left until [expiresAtEpochSec]. */
fun countdown(nowEpochSec: Long, expiresAtEpochSec: Long): String {
    val left = (expiresAtEpochSec - nowEpochSec).coerceAtLeast(0)
    return "%d:%02d".format(left / 60, left % 60)
}

@HiltViewModel
class SignInViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val signIn: DeviceSignIn,
    private val adder: AccountAdder,
    private val people: People,
) : ViewModel() {
    /** Set when this person must sign in again ("Who's watching?"): the screen also offers to remove them. */
    val personId: String? = saved.get<String>("personId")

    /** Their name, for the question before removing them. */
    val personName: String? get() = people.all.value.find { it.id == personId }?.name()

    internal var nowEpochSec: () -> Long = { System.currentTimeMillis() / 1000 }

    private val _state = MutableStateFlow<SignInState>(SignInState.Requesting)
    val state: StateFlow<SignInState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        request()
    }

    fun newCode() = request()

    /** "Remove from this TV", once confirmed: the person goes, with their settings, resume points and sign-in. */
    fun remove() {
        personId?.let(people::remove)
    }

    private fun request() {
        job?.cancel()
        _state.value = SignInState.Requesting
        job = viewModelScope.launch {
            val code = try {
                signIn.start()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.value = SignInState.Failed(SignInProblem.NoCode)
                return@launch
            }
            val shown = SignInState.Showing(code, nowEpochSec() + code.expiresInSec)
            _state.value = shown
            _state.value = poll(shown)
        }
    }

    /** Asks Twitch until the code [shown] is used, refused or over; gives how it ended. */
    private suspend fun poll(shown: SignInState.Showing): SignInState {
        var interval = shown.code.intervalSec * 1_000L
        var failures = 0
        while (true) {
            delay(interval)
            val result = try {
                signIn.poll(shown.code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Anything else than a failure that passes (an answer we cannot read) must show an error, never crash the app.
                if (!e.passes()) return SignInState.Failed(SignInProblem.Refused)
                null
            }
            when (result) {
                // The code is still good, and the asking goes on; said after three in a row.
                null -> if (++failures >= UNREACHABLE_AFTER) _state.value = shown.copy(unreachable = true)
                PollResult.Pending -> _state.value = shown
                PollResult.SlowDown -> interval += 5_000
                PollResult.Expired -> return SignInState.Expired(shown.code)
                PollResult.Denied -> return SignInState.Failed(SignInProblem.Refused)
                is PollResult.Success -> return add(result.token, shown, interval)
            }
            if (result != null) failures = 0
            if (nowEpochSec() >= shown.expiresAtEpochSec) return SignInState.Expired(shown.code)
        }
    }

    /**
     * The person this account belongs to is added (or refreshed) and is now the one watching. Confirmed on the phone, it
     * must not be asked for twice: with Twitch out of reach, it is tried again until it answers.
     */
    private suspend fun add(token: AuthToken, shown: SignInState.Showing, interval: Long): SignInState {
        while (true) {
            when (adder.add(token)) {
                is AddResult.Added -> return SignInState.Done
                AddResult.Refused -> return SignInState.Failed(SignInProblem.Refused)
                AddResult.Full -> return SignInState.Failed(SignInProblem.Full)
                AddResult.Unreachable -> _state.value = shown.copy(unreachable = true)
            }
            delay(interval)
        }
    }

    private companion object {
        const val UNREACHABLE_AFTER = 3
    }
}

/** The network dropped, or Twitch is busy or down: not an answer about the code. */
private fun Exception.passes(): Boolean = this is IOException && (this !is TwitchHttpException || code == 429 || code >= 500)
