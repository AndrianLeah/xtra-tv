package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Who an account is, asked with that account's own token (Plan 8: adding a person, the upgrade from 0.2). */
class IdentityQueriesTest {
    private val server = MockWebServer()
    private lateinit var identities: IdentityQueries

    @Before
    fun setUp() {
        server.start()
        identities = IdentityQueries(GqlClient(OkHttpClient(), FakeTokens(), deviceId = "0123456789abcdef0123456789abcdef", endpoint = server.url("/gql")))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun theGivenTokenIsAsked() = runTest {
        server.enqueue(MockResponse().setBody(fixture("identity.json")))

        val identity = identities.identity(AuthToken("given", null, 0))

        assertEquals(TwitchIdentity("123", "andrian", "Andrian", "https://static-cdn.jtvnw.net/a.png"), identity)
        assertEquals("OAuth given", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun aRefusedTokenHasNoIdentity() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("{}"))

        assertNull(identities.identity(AuthToken("old", null, 0)))
        // Not the app's own token: no refresh and no second try.
        assertEquals(1, server.requestCount)
    }
}
