package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.settings.SectionShape
import io.github.andrianleah.xtratv.core.accounts.MAX_PEOPLE
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.navigation.Route
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.AppStrings
import io.github.andrianleah.xtratv.core.settings.SettingItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** Settings → Account (mockups 4 and 5): who is watching, Add person, At start, Sign out of one person. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountSectionTest {
    private val a = Person("a", "1", "andrian", "Andrian", null)
    private val b = Person("b", "2", "mia", "Mia", null)
    private val people = FakePeople(a, b).also { it.select("a") }
    private val calls = mutableListOf<String>()
    private val strings = object : AppStrings {
        override val locale = MutableStateFlow(Locale.ENGLISH)
        override fun get(id: Int, vararg args: Any) = when (id) {
            R.string.account_at_start_ask -> if (locale.value == Locale.ITALIAN) "chiedi" else "ask"
            R.string.account_at_start_open -> "open:${args[0]}"
            R.string.account_sign_out_title -> "title:${args[0]}"
            else -> "text"
        }
    }
    private val section = accountSection(people, strings)

    private fun item(index: Int) = section.items[index] as SettingItem.Action
    private fun scope(answer: Boolean) = object : ActionScope {
        override fun navigate(route: Route, clearBackStack: Boolean) { calls += "navigate:$route:$clearBackStack" }
        override suspend fun confirm(title: String, message: String, action: String): Boolean {
            calls += "confirm:$title"
            return answer
        }
    }

    /** The colour and the shape the design file gives this section (Settings — section focused). */
    @Test
    fun theSectionHasItsOwnColourAndShape() = assertEquals(1 to SectionShape.Clover4, section.colour to section.shape)

    @Test
    fun theRowsFollowTheLanguage() = runTest {
        val seen = mutableListOf<String?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { item(2).detail.collect { seen += it } }
        strings.locale.value = Locale.ITALIAN
        assertEquals(listOf<String?>("ask", "chiedi"), seen)
    }

    /** Review Focus 5: the name comes from the people list, so a switch shows the new person at once. */
    @Test
    fun theAccountRowShowsTheCurrentPersonWithoutNetwork() = runTest {
        assertEquals("Andrian", item(0).detail.first())
        people.select("b")
        assertEquals("Mia", item(0).detail.first())
    }

    @Test
    fun addPersonOpensSignInWithAWayBack() = runTest {
        item(1).run(scope(true))
        assertEquals(listOf("navigate:${SignInRoute(back = true)}:false"), calls)
    }

    /** The TV holds at most [MAX_PEOPLE]: with that many, there is no one more to add, so the row is not shown. */
    @Test
    fun addPersonIsHiddenWithFivePeople() = runTest {
        assertEquals(true, item(1).shown.first())
        (3..MAX_PEOPLE).forEach { people.upsert(Person("p$it", "$it", "p$it", "P$it", null)) }
        assertEquals(MAX_PEOPLE, people.all.value.size)
        assertEquals(false, item(1).shown.first())
        people.remove("p3")
        assertEquals(true, item(1).shown.first())
    }

    @Test
    fun atStartCyclesThroughThePeople() = runTest {
        people.upsert(Person("c", "3", "c", "C", null, needsSignIn = true))

        assertEquals("ask", item(2).detail.first())
        item(2).run(scope(true))
        assertEquals("open:Andrian", item(2).detail.first())
        item(2).run(scope(true))
        assertEquals("open:Mia", item(2).detail.first())
        item(2).run(scope(true))
        assertEquals("ask", item(2).detail.first())
    }

    @Test
    fun signOutAsksFirst() = runTest {
        item(3).run(scope(false))

        assertEquals(listOf("confirm:title:Andrian"), calls)
        assertEquals(emptyList<String>(), people.removed)
    }

    @Test
    fun signOutRemovesOnlyTheCurrentPerson() = runTest {
        item(3).run(scope(true))

        assertEquals(listOf("a"), people.removed)
        assertEquals(listOf(b), people.all.value)
    }

    /** Review Focus 3: never a Following with no one; the start rule decides, with nothing behind. */
    @Test
    fun signOutWithOthersLeftFollowsTheStartRule() = runTest {
        item(3).run(scope(true))

        assertEquals("navigate:${WhoRoute(auto = true)}:true", calls.last())
    }
}
