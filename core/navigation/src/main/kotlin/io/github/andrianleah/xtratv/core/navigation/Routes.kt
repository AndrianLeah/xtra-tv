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

/** The "Update available" dialog, over the screen it was offered on. */
@Serializable
data object UpdateRoute

/** A category's live streams; [name] looks them up, [displayName] is the title. */
@Serializable
data class CategoryRoute(val name: String, val displayName: String)

/** A channel's page: its stream when live, its past broadcasts and clips. */
@Serializable
data class ChannelRoute(val login: String)

/** A past broadcast of [login]'s channel. */
@Serializable
data class VodRoute(val videoId: String, val login: String)

/** A clip of [login]'s channel. */
@Serializable
data class ClipRoute(val slug: String, val login: String)

/**
 * Debug builds only, for ad tests: [master] plays that playlist instead of resolving one, and [forceBreakAfterS] acts
 * as an ad break with no clean copy that many seconds after the stream starts.
 */
@Serializable
data class PlayerRoute(val login: String, val master: String? = null, val forceBreakAfterS: Int? = null)
