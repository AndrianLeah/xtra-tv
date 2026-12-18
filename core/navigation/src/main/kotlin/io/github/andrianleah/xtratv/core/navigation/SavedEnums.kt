package io.github.andrianleah.xtratv.core.navigation

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.enumOrNull

/** The entry of [E] whose name was saved under [key]; null when nothing is saved or the name is no entry's (an old name after an update). */
inline fun <reified E : Enum<E>> SavedStateHandle.enumOrNull(key: String): E? =
    enumOrNull<E>(get<String>(key))
