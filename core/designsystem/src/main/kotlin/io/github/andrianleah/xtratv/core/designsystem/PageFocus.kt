package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester

/**
 * The focus of a page with [TabsWithPill] (Browse, a category's and a channel's page): whether the pill's panel is open
 * ([choosing]), whether the list under the tabs takes the focus when it shows ([listTakesFocus]), and the pill's and the
 * selected tab's requesters.
 */
@Stable
class ChoicesFocus internal constructor(
    listTakesFocus: MutableState<Boolean>,
    choosing: MutableState<Boolean>,
    val pillFocus: FocusRequester,
    val selectedTab: FocusRequester,
) {
    var choosing by choosing

    /**
     * The list takes the focus when it shows: on arrival, after a tab is pressed, and after a button in its place that
     * starts it over. Not once the panel has opened: a list reloading behind the panel leaves the focus in it, and closing
     * the panel puts the focus on the pill.
     */
    var listTakesFocus by listTakesFocus

    /** The pill's press: the list stops taking the focus, then the panel opens. */
    fun openPanel() {
        listTakesFocus = false
        choosing = true
    }

    /** The panel's Back: the pill takes the focus while the panel still holds it, then the panel closes. */
    fun closePanel() {
        pillFocus.requestFocus()
        choosing = false
    }

    /** A tab, Try again or a button in the list's place: the list takes the focus again, then [action] runs. */
    fun startOver(action: () -> Unit) {
        listTakesFocus = true
        action()
    }
}

/**
 * A [ChoicesFocus] whose list takes the focus from the start if [listTakesFocus]. A new [key] starts that again from the
 * value given with it (the channel page's: the card opened last decides); the panel and the requesters stay.
 */
@Composable
fun rememberChoicesFocus(listTakesFocus: Boolean = true, key: Any? = null): ChoicesFocus {
    val takes = remember(key) { mutableStateOf(listTakesFocus) }
    val choosing = remember { mutableStateOf(false) }
    val pillFocus = remember { FocusRequester() }
    val selectedTab = remember { FocusRequester() }
    return remember(takes) { ChoicesFocus(takes, choosing, pillFocus, selectedTab) }
}

/** The question before an unfollow on a page's Follow (a channel's, a category's): whether it is [asking], and Follow's requester. */
@Stable
class FollowQuestion internal constructor(asking: MutableState<Boolean>) {
    var asking by asking
    val followFocus = FocusRequester()
}

/** A [FollowQuestion] that stays open through a configuration change; after it, Follow has the focus again, whatever the answer. */
@Composable
fun rememberFollowQuestion(): FollowQuestion {
    val asking = rememberSaveable { mutableStateOf(false) }
    val question = remember(asking) { FollowQuestion(asking) }
    FocusAfter(question.asking, question.followFocus)
    return question
}

/**
 * Once a question is no longer [asking], [to] has the focus, whatever the answer. Not before: its dialog lets no focus out
 * while it shows, and takes the focus with it when it goes.
 */
@Composable
fun FocusAfter(asking: Boolean, to: FocusRequester) {
    var asked by remember { mutableStateOf(false) }
    LaunchedEffect(asking) {
        if (!asking && asked) to.requestFocus()
        asked = asking
    }
}
