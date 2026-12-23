package io.github.andrianleah.xtratv.feature.signin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.andrianleah.xtratv.core.accounts.AccountAdder
import io.github.andrianleah.xtratv.core.accounts.AddResult
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.DeviceCode
import io.github.andrianleah.xtratv.core.twitch.DeviceSignIn
import io.github.andrianleah.xtratv.core.twitch.PollResult
import io.github.andrianleah.xtratv.core.twitch.TwitchHttpException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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

    /** Answers a finished sign-in with each of [answers], the last one again once they run out. */
    private class FakeAdder(vararg answers: AddResult = arrayOf(AddResult.Added(Person("p1", "123", "andrian", "Andrian", null)))) : AccountAdder {
        private val answers = ArrayDeque(answers.toList())
        val added = mutableListOf<AuthToken>()
        override suspend fun add(token: AuthToken): AddResult { added += token; return if (answers.size > 1) answers.removeFirst() else answers.first() }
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
        assertEquals(listOf(token), adder.added)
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
        assertEquals(SignInState.Failed(SignInProblem.Refused), denied.state.value)

        val signIn = FakeSignIn(this).apply { codes += listOf({ throw IOException("offline") }, { code(3) }) }
        val failing = viewModel(signIn, FakeAdder())
        runCurrent()
        assertEquals(SignInState.Failed(SignInProblem.NoCode), failing.state.value)

        failing.newCode()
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

        assertEquals(SignInState.Failed(SignInProblem.Refused), vm.state.value)
        stopPolling()
    }

    @Test
    fun countdownFormatsMinutesAndSeconds() {
        assertEquals("29:41", countdown(0, 1_781))
        assertEquals("0:05", countdown(0, 5))
        assertEquals("0:00", countdown(100, 5))
    }

    /** Confirmed on the phone, then Twitch cannot be reached: the sign-in is kept and added once it answers, with no new code. */
    @Test
    fun aConfirmedSignInOutlivesTheNetwork() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += { PollResult.Success(token) }
        }
        val adder = FakeAdder(AddResult.Unreachable, AddResult.Unreachable, AddResult.Added(Person("p1", "123", "andrian", "Andrian", null)))
        val vm = viewModel(signIn, adder)

        advanceTimeBy(5_001)
        assertEquals(true, (vm.state.value as SignInState.Showing).unreachable)
        advanceTimeBy(10_000)

        assertEquals(SignInState.Done, vm.state.value)
        assertEquals(List(3) { token }, adder.added)
        assertEquals("the used code is not asked again", 1, signIn.pollTimes.size)
        stopPolling()
    }

    /** Each failure says what to do about it: the same words for all sent people to check the network. */
    @Test
    fun aSignInThatCannotBeAddedSaysWhy() = runTest(dispatcher) {
        for ((answer, why) in listOf(AddResult.Refused to SignInProblem.Refused, AddResult.Full to SignInProblem.Full)) {
            val signIn = FakeSignIn(this).apply {
                codes += { code(1) }
                polls += { PollResult.Success(token) }
            }
            val vm = viewModel(signIn, FakeAdder(answer))
            advanceTimeBy(5_001)
            assertEquals(SignInState.Failed(why), vm.state.value)
        }
        stopPolling()
    }

    /** Twitch down or busy for a moment is no answer about the code. */
    @Test
    fun twitchDownKeepsTheCode() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += listOf({ throw TwitchHttpException(503, "down") }, { throw TwitchHttpException(429, "busy") }, { PollResult.Success(token) })
        }
        val vm = viewModel(signIn)

        advanceTimeBy(10_001)
        assertEquals(code(1), (vm.state.value as SignInState.Showing).code)
        advanceTimeBy(5_000)
        assertEquals(SignInState.Done, vm.state.value)
        stopPolling()
    }

    @Test
    fun twitchRefusingTheCodeFails() = runTest(dispatcher) {
        val vm = viewModel(FakeSignIn(this).apply { codes += { code(1) }; polls += { throw TwitchHttpException(400, "no such code") } })
        advanceTimeBy(5_001)
        assertEquals(SignInState.Failed(SignInProblem.Refused), vm.state.value)
        stopPolling()
    }

    /** Offline to the end of its half hour, the code stayed on the screen at 0:00. */
    @Test
    fun aCodeExpiresOfflineToo() = runTest(dispatcher) {
        val signIn = FakeSignIn(this).apply {
            codes += { code(1) }
            polls += List(1_000) { { throw IOException("offline") } }
        }
        val vm = viewModel(signIn)
        vm.nowEpochSec = { testScheduler.currentTime / 1_000 }

        advanceTimeBy(1_801_000)

        assertEquals(SignInState.Expired(code(1)), vm.state.value)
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
