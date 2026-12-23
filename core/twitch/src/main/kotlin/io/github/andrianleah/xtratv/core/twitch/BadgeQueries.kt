package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.Badge
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The chat's badges (plain query, checked against Twitch on 2026-12-13: answers without an account). */
class BadgeQueries(private val gql: GqlClient) : BadgeSource {
    override suspend fun badges(channelLogin: String): List<Badge> =
        gql.query(BADGES_QUERY, buildJsonObject { put("login", channelLogin) }, withAuth = false) { data: BadgesData ->
            val global = data.badges
            val own = data.user?.broadcastBadges
            // One of the two lists is worth showing without the other.
            if (global == null && own == null) null else merged(global.orEmpty() + own.orEmpty())
        }.orEmpty()

    /** Each set and version once: the last of [badges] wins. */
    private fun merged(badges: List<BadgeJson>): List<Badge> = badges.mapNotNull { it.toBadge() }.associateBy { BadgeRef(it.setId, it.version) }.values.toList()

    private fun BadgeJson.toBadge(): Badge? = Badge(setID ?: return null, version ?: return null, imageURL ?: return null, title.orEmpty())

    @Serializable private class BadgesData(val badges: List<BadgeJson>? = null, val user: BadgesUser? = null)
    @Serializable private class BadgesUser(val broadcastBadges: List<BadgeJson>? = null)
    @Serializable private class BadgeJson(val setID: String? = null, val version: String? = null, val imageURL: String? = null, val title: String? = null)

    companion object {
        const val BADGES_QUERY = "query Badges(\$login: String!) { badges { setID version imageURL(size: DOUBLE) title } " +
            "user(login: \$login) { broadcastBadges { setID version imageURL(size: DOUBLE) title } } }"
    }
}
