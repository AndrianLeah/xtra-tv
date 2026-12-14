package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.accounts.People
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.twitch.DeviceSignIn
import io.github.andrianleah.xtratv.core.twitch.PollResult
import io.github.andrianleah.xtratv.core.accounts.AccountAdder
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

    /** [unreachable]: the last polls failed on the network; polling goes on. */
    data class Showing(val code: DeviceCode, val expiresAtEpochSec: Long, val unreachable: Boolean = false) : SignInState

    data class Expired(val code: DeviceCode) : SignInState

    data object Failed : SignInState

    data object Done : SignInState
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

    fun retry() = request()

    private fun request() {
        job?.cancel()
        _state.value = SignInState.Requesting
        job = viewModelScope.launch {
            val code = try {
                signIn.start()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = SignInState.Failed
                return@launch
            }
            val expiresAt = nowEpochSec() + code.expiresInSec
            _state.value = SignInState.Showing(code, expiresAt)
            poll(code, expiresAt)
        }
    }

    private suspend fun poll(code: DeviceCode, expiresAt: Long) {
        var interval = code.intervalSec * 1_000L
        var failures = 0
        while (true) {
            delay(interval)
            val result = try {
                signIn.poll(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: TwitchHttpException) {
                _state.value = SignInState.Failed
                return
            } catch (e: IOException) {
                // A network drop: keep the code and keep polling, but say so after three in a row.
                if (++failures >= 3) _state.value = SignInState.Showing(code, expiresAt, unreachable = true)
                continue
            } catch (e: Exception) {
                // Anything else (an answer we cannot read) must show an error, never crash the app.
                _state.value = SignInState.Failed
                return
            }
            failures = 0
            when (result) {
                PollResult.Pending -> _state.value = SignInState.Showing(code, expiresAt)
                PollResult.SlowDown -> interval += 5_000
                PollResult.Expired -> return run { _state.value = SignInState.Expired(code) }
                PollResult.Denied -> return run { _state.value = SignInState.Failed }
                is PollResult.Success -> {
                    // The person this account belongs to is added (or refreshed) and is now the one watching.
                    _state.value = if (adder.add(result.token) != null) SignInState.Done else SignInState.Failed
                    return
                }
            }
            if (nowEpochSec() >= expiresAt) return run { _state.value = SignInState.Expired(code) }
        }
    }
}
