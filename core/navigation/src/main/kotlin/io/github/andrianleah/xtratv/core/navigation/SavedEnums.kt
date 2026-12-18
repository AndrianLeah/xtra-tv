package io.github.andrianleah.xtratv.core.navigation

import androidx.lifecycle.SavedStateHandle

/** The entry of [E] whose name was saved under [key]; null when nothing is saved or the name is no entry's (an old name after an update). */
inline fun <reified E : Enum<E>> SavedStateHandle.enumOrNull(key: String): E? =
    get<String>(key)?.let { name -> enumValues<E>().find { it.name == name } }
