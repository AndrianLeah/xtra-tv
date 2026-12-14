package io.github.andrianleah.xtratv.core.model

/** Who a Twitch account is: its stable [id], its [login], the name it shows and its profile picture. */
data class TwitchIdentity(
    val id: String,
    val login: String,
    val displayName: String,
    val pictureUrl: String?,
)
