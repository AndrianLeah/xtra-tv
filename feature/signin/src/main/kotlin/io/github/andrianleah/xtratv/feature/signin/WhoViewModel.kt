package io.github.andrianleah.xtratv.feature.signin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.accounts.MAX_PEOPLE
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.accounts.StartScreen
import io.github.andrianleah.xtratv.core.accounts.startScreen
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Where "Who's watching?" goes next: in as the person chosen, or to Sign in. */
sealed interface WhoNext {
    data object Enter : WhoNext
    data class SignIn(val route: SignInRoute) : WhoNext
}

/** "Who's watching?" (mockups 1 and 2). With `auto` (the app starting), the start rule may skip it altogether. */
@HiltViewModel
class WhoViewModel @Inject constructor(saved: SavedStateHandle, private val people: People) : ViewModel() {
    private val auto: Boolean = saved.get<Boolean>("auto") ?: false

    val all: StateFlow<List<Person>> get() = people.all

    /** The person who watched last has the focus, so OK enters as them. */
    val focusId: String? get() = people.lastWatched?.takeIf { id -> people.all.value.any { it.id == id } } ?: people.all.value.firstOrNull()?.id

    val canAdd: Boolean get() = people.all.value.size < MAX_PEOPLE

    /** At once, before anything shows: null when the people are to be shown. */
    fun start(): WhoNext? {
        if (!auto) return null
        return when (val screen = startScreen(people.all.value, people.atStart.value)) {
            StartScreen.SignIn -> WhoNext.SignIn(SignInRoute())
            StartScreen.WhoIsWatching -> null
            is StartScreen.Enter -> {
                people.select(screen.personId)
                WhoNext.Enter
            }
        }
    }

    fun choose(id: String): WhoNext {
        val person = people.all.value.find { it.id == id } ?: return WhoNext.SignIn(SignInRoute(back = true))
        if (person.needsSignIn) return WhoNext.SignIn(SignInRoute(back = true, personId = person.id))
        people.select(person.id)
        return WhoNext.Enter
    }
}
