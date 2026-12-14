package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.twitch.DeviceSignIn
import io.github.andrianleah.xtratv.core.twitch.PollResult
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.accounts.AccountAdder
import io.github.andrianleah.xtratv.core.accounts.Person
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val token = AuthToken("access", "refresh", 9_999)
    private fun code(n: Int) = DeviceCode("device$n", "CODE000$n", "https://www.twitch.tv/activate?device-code=CODE000$n", 1_800, 5)

    private class FakeSignIn(private val scope: TestScope) : DeviceSignIn {
        val codes = ArrayDeque<() -> DeviceCode>()
        val polls = ArrayDeque<() -> PollResult>()
        val pollTimes = mutableListOf<Long>()
        override suspend fun start(): DeviceCode = codes.removeFirst()()
        override suspend fun poll(code: DeviceCode): PollResult {
            pollTimes += scope.testScheduler.currentTime
            return polls.removeFirstOrNull()?.invoke() ?: PollResult.Pending
        }
    }

    /** Adds whoever signs in; [answer] null: the account could not be read. */
    private class FakeAdder(var answer: Person? = Person("p1", "123", "andrian", "Andrian", null)) : AccountAdder {
        var added: AuthToken? = null
        override suspend fun add(token: AuthToken): Person? { added = token; return answer }
    }

    private val created = mutableListOf<SignInViewModel>()

    private fun viewModel(signIn: DeviceSignIn, adder: AccountAdder = FakeAdder(), people: FakePeople = FakePeople(), personId: String? = null): SignInViewModel =
        SignInViewModel(SavedStateHandle(mapOf("back" to false, "personId" to personId)), signIn, adder, people).also { created += it }

    /** Polling goes on while a code is shown; in virtual time it would never let the test end. */
    private fun stopPolling() = created.forEach { it.viewModelScope.cancel() }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun aFinishedSignInAddsThePerson() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += listOf({ PollResult.Pending }, { PollResult.Pending }, { PollResult.Success(token) })
        }
        val adder = FakeAdder()
        val vm = viewModel(signIn, adder)

        runCurrent()
        assertTrue(vm.state.value.toString(), vm.state.value is SignInState.Showing)
        advanceTimeBy(15_001)

        assertEquals(SignInState.Done, vm.state.value)
        assertEquals(token, adder.added)
        assertEquals(listOf(5_000L, 10_000L, 15_000L), signIn.pollTimes)
        stopPolling()
    }

    @Test
    fun slowDownAddsFiveSeconds() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += listOf({ PollResult.SlowDown }, { PollResult.Pending })
        }
        viewModel(signIn, FakeAdder())

        advanceTimeBy(15_001)

        assertEquals(listOf(5_000L, 15_000L), signIn.pollTimes)
        stopPolling()
    }

    @Test
    fun expiredShowsNewCodeAndNewCodeRestarts() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += listOf({ code(1) }, { code(2) })
            polls += { PollResult.Expired }
        }
        val vm = viewModel(signIn, FakeAdder())

        advanceTimeBy(5_001)
        assertEquals(SignInState.Expired(code(1)), vm.state.value)

        vm.newCode()
        runCurrent()
        assertEquals(code(2), (vm.state.value as SignInState.Showing).code)
        stopPolling()
    }

    @Test
    fun deniedOrStartFailureFails() = runTest(dispatcher) {
        val denied = viewModel(FakeSignIn(this).apply { codes += { code(1) }; polls += { PollResult.Denied } }, FakeAdder())
        advanceTimeBy(5_001)
        assertEquals(SignInState.Failed, denied.state.value)

        val signIn = FakeSignIn(this).apply { codes += listOf({ throw IOException("offline") }, { code(3) }) }
        val failing = viewModel(signIn, FakeAdder())
        runCurrent()
        assertEquals(SignInState.Failed, failing.state.value)

        failing.retry()
        runCurrent()
        assertEquals(code(3), (failing.state.value as SignInState.Showing).code)
        stopPolling()
    }

    @Test
    fun networkErrorsAreShownNotSwallowed() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += List(3) { { throw IOException("Wi-Fi dropped") } }
            polls += { PollResult.Pending }
        }
        val vm = viewModel(signIn, FakeAdder())

        advanceTimeBy(15_001)
        assertEquals(true, (vm.state.value as SignInState.Showing).unreachable)

        advanceTimeBy(5_000)
        assertEquals(false, (vm.state.value as SignInState.Showing).unreachable)
        assertEquals(4, signIn.pollTimes.size)
        stopPolling()
    }

    @Test
    fun unexpectedPollErrorFailsWithoutCrashing() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += { throw IllegalStateException("a field Twitch did not send") }
        }
        val vm = viewModel(signIn)

        advanceTimeBy(5_001)

        assertEquals(SignInState.Failed, vm.state.value)
        stopPolling()
    }

    @Test
    fun countdownFormatsMinutesAndSeconds() {
        assertEquals("29:41", countdown(0, 1_781))
        assertEquals("0:05", countdown(0, 5))
        assertEquals("0:00", countdown(100, 5))
    }

    @Test
    fun anAccountThatCannotBeReadFails() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += listOf({ PollResult.Success(token) })
        }
        val vm = viewModel(signIn, FakeAdder(answer = null))

        runCurrent()
        advanceTimeBy(5_001)

        assertEquals(SignInState.Failed, vm.state.value)
        stopPolling()
    }

    /** Mockup 6: "Remove from this TV" takes the person off, with their data (after the screen's confirmation). */
    @Test
    fun removeTakesThePersonOff() = runTest(dispatcher) {
        val people = FakePeople(Person("a", "1", "andrian", "Andrian", null), Person("b", "2", "mia", "Mia", null, needsSignIn = true))
        val vm = viewModel(FakeSignIn(this).apply { codes += { code(1) } }, people = people, personId = "b")

        vm.remove()

        assertEquals(listOf("b"), people.removed)
        stopPolling()
    }
}
