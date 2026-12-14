package io.github.andrianleah.xtratv.feature.signin

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.accounts.MAX_PEOPLE
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WhoViewModelTest {
    private val a = Person("a", "1", "andrian", "Andrian", null)
    private val b = Person("b", "2", "mia", "Mia", null)

    private fun vm(people: FakePeople, auto: Boolean = false) = WhoViewModel(SavedStateHandle(mapOf("auto" to auto)), people)

    @Test
    fun theLastWatcherHasTheFocus() {
        val people = FakePeople(a, b).also { it.select("b") }
        assertEquals("b", vm(people).focusId)
    }

    @Test
    fun choosingAPersonSelectsThem() {
        val people = FakePeople(a, b)

        assertEquals(WhoNext.Enter, vm(people).choose("b"))
        assertEquals("b", people.current.value?.id)
    }

    @Test
    fun aPersonToSignInAgainOpensSignIn() {
        val people = FakePeople(a, b.copy(needsSignIn = true)).also { it.select("a") }

        assertEquals(WhoNext.SignIn(SignInRoute(back = true, personId = "b")), vm(people).choose("b"))
        assertEquals("a", people.current.value?.id)
    }

    @Test
    fun fivePeopleHideAdd() {
        val four = (1 until MAX_PEOPLE).map { Person("p$it", "$it", "p$it", "P$it", null) }
        assertTrue(vm(FakePeople(*four.toTypedArray())).canAdd)
        assertFalse(vm(FakePeople(*(four + Person("p5", "5", "p5", "P5", null)).toTypedArray())).canAdd)
    }

    @Test
    fun autoEntersTheOnlyPerson() {
        val people = FakePeople(a)

        assertEquals(WhoNext.Enter, vm(people, auto = true).start())
        assertEquals("a", people.current.value?.id)
    }

    @Test
    fun autoAsksWithTwo() = assertNull(vm(FakePeople(a, b), auto = true).start())

    @Test
    fun autoWithNobodySignsIn() = assertEquals(WhoNext.SignIn(SignInRoute()), vm(FakePeople(), auto = true).start())

    /** The top bar's picture: always the people, even with one. */
    @Test
    fun withoutAutoItAlwaysAsks() = assertNull(vm(FakePeople(a), auto = false).start())
}
