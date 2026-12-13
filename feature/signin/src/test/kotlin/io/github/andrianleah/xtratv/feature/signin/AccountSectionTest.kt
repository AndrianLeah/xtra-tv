package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.settings.ActionScope
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.twitch.CurrentUserSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountSectionTest {
    private val calls = mutableListOf<String>()
    private val tokens = object : TokenStore {
        override suspend fun save(token: AuthToken) = Unit
        override suspend fun clear() { calls += "clear" }
        override fun signedIn() = true
        override suspend fun current(): AuthToken? = null
        override suspend fun refreshed(): AuthToken? = null
    }
    private val section = accountSection(tokens, CurrentUserSource { "Luna" })

    @Test
    fun showsWhoIsSignedIn() = runTest {
        assertEquals("Luna", (section.items[0] as SettingItem.Action).detail.first())
    }

    /** Back on Sign in must leave the app, not return to Settings with a token that is gone. */
    @Test
    fun signOutClearsTheTokenAndTheBackStack() = runTest {
        val scope = object : ActionScope {
            override fun navigate(route: Any, clearBackStack: Boolean) { calls += "navigate:$route:$clearBackStack" }
        }
        (section.items[1] as SettingItem.Action).run(scope)
        assertEquals(listOf("clear", "navigate:$SignInRoute:true"), calls)
    }
}
