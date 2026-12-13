package io.github.andrianleah.xtratv.core.navigation

import kotlinx.serialization.Serializable

/** Routes more than one feature uses live here, so features never depend on each other. */
@Serializable
data object SignInRoute

@Serializable
data object FollowingRoute

@Serializable
data object BrowseRoute

@Serializable
data object SearchRoute

@Serializable
data object SettingsRoute

/** A category's live streams; [name] looks them up, [displayName] is the title. */
@Serializable
data class CategoryRoute(val name: String, val displayName: String)

/** [master] plays that playlist instead of resolving one: debug builds only, for ad tests. */
@Serializable
data class PlayerRoute(val login: String, val master: String? = null)
