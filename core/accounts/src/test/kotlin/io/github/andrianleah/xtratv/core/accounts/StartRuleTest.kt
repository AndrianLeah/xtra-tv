package io.github.andrianleah.xtratv.core.accounts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartRuleTest {
    private val a = Person("a", "1", "andrian", "Andrian", null)
    private val b = Person("b", "2", "wife", "Wife", null)

    @Test
    fun nobodySignsIn() = assertEquals(StartScreen.SignIn, startScreen(emptyList(), AtStart.Ask))

    @Test
    fun onePersonEntersDirectly() = assertEquals(StartScreen.Enter("a"), startScreen(listOf(a), AtStart.Ask))

    @Test
    fun twoPeopleAsk() = assertEquals(StartScreen.WhoIsWatching, startScreen(listOf(a, b), AtStart.Ask))

    @Test
    fun aFixedPersonEnters() = assertEquals(StartScreen.Enter("b"), startScreen(listOf(a, b), AtStart.OpenAs("b")))

    /** Review Focus 2: never straight into an account that must sign in again. */
    @Test
    fun aFixedPersonWhoMustSignInAgainAsks() =
        assertEquals(StartScreen.WhoIsWatching, startScreen(listOf(a, b.copy(needsSignIn = true)), AtStart.OpenAs("b")))

    @Test
    fun theOnlyPersonWhoMustSignInAgainAsks() =
        assertEquals(StartScreen.WhoIsWatching, startScreen(listOf(a.copy(needsSignIn = true)), AtStart.Ask))

    @Test
    fun awayHalfAnHourStartsAgain() {
        assertFalse(startsAgain(29 * 60_000L))
        assertTrue(startsAgain(1_800_000L))
        assertTrue(startsAgain(31 * 60_000L))
    }
}
