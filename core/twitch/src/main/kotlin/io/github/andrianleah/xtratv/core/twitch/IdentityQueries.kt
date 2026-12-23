package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.AuthToken
import io.github.andrianleah.xtratv.core.model.TwitchIdentity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject

/** Who an account is, asked with its own token. */
class IdentityQueries(private val gql: GqlClient) : IdentitySource {
    override suspend fun identity(token: AuthToken): TwitchIdentity? =
        gql.queryAs(token, IDENTITY_QUERY, buildJsonObject { }) { data: IdentityData -> data.currentUser?.toIdentity() }

    private fun CasterJson.toIdentity(): TwitchIdentity? {
        val userId = id ?: return null
        val userLogin = login ?: return null
        return TwitchIdentity(userId, userLogin, displayName ?: userLogin, profileImageURL)
    }

    @Serializable private class IdentityData(val currentUser: CasterJson? = null)

    companion object {
        const val IDENTITY_QUERY = "query Identity { currentUser { id login displayName profileImageURL(width: 150) } }"
    }
}
