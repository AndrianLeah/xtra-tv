package io.github.andrianleah.xtratv.feature.settings

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import javax.inject.Inject

/** Every section the modules contributed, in their order; the screen knows none of them by name. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    sections: Set<@JvmSuppressWildcards SettingsSection>,
    val store: SettingsStore,
) : ViewModel() {
    val sections: List<SettingsSection> = sections.sortedBy { it.order }
}
