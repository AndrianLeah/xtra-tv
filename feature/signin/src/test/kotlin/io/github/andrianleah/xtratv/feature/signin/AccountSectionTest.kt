package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.SettingItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Settings → Account (mockups 4 and 5): who is watching, Add person, At start, Sign out of one person. */
class AccountSectionTest {
    private val a = Person("a", "1", "andrian", "Andrian", null)
    private val b = Person("b", "2", "mia", "Mia", null)
    private val people = FakePeople(a, b).also { it.select("a") }
    private val calls = mutableListOf<String>()
    private val strings = Strings { id, args ->
        when (id) {
            R.string.account_at_start_ask -> "ask"
            R.string.account_at_start_open -> "open:${args[0]}"
            R.string.account_sign_out_title -> "title:${args[0]}"
            else -> "text"
        }
    }
    private val section = accountSection(people, strings)

    private fun item(index: Int) = section.items[index] as SettingItem.Action
    private fun scope(answer: Boolean) = object : ActionScope {
        override fun navigate(route: Any, clearBackStack: Boolean) { calls += "navigate:$route:$clearBackStack" }
        override suspend fun confirm(title: String, message: String, action: String): Boolean {
            calls += "confirm:$title"
            return answer
        }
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
