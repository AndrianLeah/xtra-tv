package io.github.andrianleah.xtratv.core.twitch

import io.github.andrianleah.xtratv.core.model.LiveStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal val gqlJson = Json { ignoreUnknownKeys = true }

/** A stream as category, Browse and channel queries return it. */
@Serializable
internal class StreamNodeJson(
    val title: String? = null,
    val viewersCount: Int? = null,
    val createdAt: String? = null,
    val previewImageURL: String? = null,
    val game: GameNameJson? = null,
    val broadcaster: CasterJson? = null,
)

@Serializable
internal class GameNameJson(val displayName: String? = null)

@Serializable
internal class CasterJson(
    val id: String? = null,
    val login: String? = null,
    val displayName: String? = null,
    val profileImageURL: String? = null,
    val primaryColorHex: String? = null,
)

@Serializable
internal class NodeEdgesJson<T>(val edges: List<NodeEdgeJson<T>> = emptyList())

@Serializable
internal class NodeEdgeJson<T>(val node: T? = null)

/** The stream of [caster] (the node's own broadcaster when null); null without a login. */
internal fun StreamNodeJson.toLiveStream(caster: CasterJson? = broadcaster): LiveStream? {
    val who = caster ?: return null
    val login = who.login ?: return null
    return LiveStream(
        userId = who.id.orEmpty(), login = login, displayName = who.displayName ?: login,
        avatarUrl = who.profileImageURL, title = title.orEmpty(), category = game?.displayName,
        viewers = viewersCount ?: 0, startedAt = createdAt, previewUrl = previewImageURL,
        colorHex = who.primaryColorHex?.takeIf { it.isNotBlank() },
    )
}
