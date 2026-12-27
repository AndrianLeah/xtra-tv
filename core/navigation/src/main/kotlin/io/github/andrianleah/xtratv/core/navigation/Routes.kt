package io.github.andrianleah.xtratv.core.navigation

import kotlinx.serialization.Serializable

/**
 * A screen of the app and its arguments. Every route lives here, so features never depend on each other; sealed, so nothing
 * else can be navigated to, and `RoutesTest` finds them all in this file to check that none carries an enum.
 */
sealed interface Route

/**
 * Sign in. [back]: opened to add a person, so Back returns to where they came from (otherwise there is nothing behind
 * it). [personId]: that person must sign in again; the screen also offers to remove them from the TV.
 */
@Serializable
data class SignInRoute(val back: Boolean = false, val personId: String? = null) : Route

/**
 * "Who's watching?" (Plan 8). [auto]: the app starting, or coming back after half an hour: the start rule decides first and
 * may go straight in, or to Sign in. Otherwise (the top bar's picture) the people are always shown.
 */
@Serializable
data class WhoRoute(val auto: Boolean = false) : Route

@Serializable
data object FollowingRoute : Route

@Serializable
data object BrowseRoute : Route

@Serializable
data object SearchRoute : Route

@Serializable
data object SettingsRoute : Route

/** "Report a problem", from Settings → About: a code that takes the last crash, or none, to a phone. */
@Serializable
data object ReportRoute : Route

/** The "Update available" dialog, over the screen it was offered on. */
@Serializable
data object UpdateRoute : Route

/** A category's live streams; [name] looks them up, [displayName] is the title. */
@Serializable
data class CategoryRoute(val name: String, val displayName: String) : Route

/** A channel's page: its stream when live, its past broadcasts and clips. */
@Serializable
data class ChannelRoute(val login: String) : Route

/**
 * A past broadcast of [login]'s channel. [fromChannel]: opened from that channel's page, so Channel in its Info goes back
 * to the page instead of opening a second one.
 */
@Serializable
data class VodRoute(val videoId: String, val login: String, val fromChannel: Boolean = false) : Route

/**
 * Search's Show all: the whole [group] of what [query] finds, a page that keeps loading. [group] is a `SearchGroup`'s
 * name: a route never carries an enum, which R8 renames (`RoutesTest`).
 */
@Serializable
data class SearchAllRoute(val query: String, val group: String) : Route

/** A clip of [login]'s channel. [fromChannel]: as for [VodRoute]. */
@Serializable
data class ClipRoute(val slug: String, val login: String, val fromChannel: Boolean = false) : Route

/**
 * [login]'s live stream. [zap]: the list it was opened from ([ZapList.encode]), for the arrows; none from a channel
 * page. [arrivedFrom]: the [ZapDirection]'s name when an arrow led here, so an offline stream is skipped that way.
 * Debug builds only, for ad tests: [master] plays that playlist instead of resolving one, and [forceBreakAfterS]
 * acts as an ad break with no clean copy that many seconds after the stream starts. [fromChannel]: as for [VodRoute]; a
 * raid or an arrow leads to another channel, so those routes keep `false`.
 */
@Serializable
data class PlayerRoute(
    val login: String,
    val master: String? = null,
    val forceBreakAfterS: Int? = null,
    val zap: String? = null,
    val arrivedFrom: String? = null,
    val fromChannel: Boolean = false,
) : Route
