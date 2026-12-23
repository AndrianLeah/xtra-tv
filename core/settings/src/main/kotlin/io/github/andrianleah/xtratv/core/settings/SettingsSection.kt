package io.github.andrianleah.xtratv.core.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.andrianleah.xtratv.core.navigation.Route
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * One section of the Settings screen, contributed by the module that owns its options through a Hilt `@IntoSet`.
 * The screen draws every section from these descriptions, so adding an option never touches the screen.
 */
data class SettingsSection(
    val id: String,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    val order: Int,
    val items: List<SettingItem>,
    /** Which of the people's colours the icon's shape takes, as the design file binds it; null is the accent. */
    val colour: Int? = null,
    val shape: SectionShape = SectionShape.Cookie4,
)

/** The shape behind a section's icon; in the order of the design system's own shapes. */
enum class SectionShape { Cookie9, Clover4, Sunny, Cookie4 }

/** A row of a section. */
sealed interface SettingItem {
    /** The name of the rows that follow, up to the next one: they are drawn as a group. */
    data class Heading(@StringRes val title: Int) : SettingItem

    data class Switch(val setting: SwitchSetting) : SettingItem

    data class Choice(val setting: ChoiceSetting<*>) : SettingItem

    /** A choice with too many options to go through one press at a time: each is a row, [detail] what it says besides its name. */
    data class Options<T>(val setting: ChoiceSetting<T>, @StringRes val detail: (T) -> Int?) : SettingItem

    /** A row that does something (sign out) instead of holding a value; [detail] is shown as its value, and the row only while [shown] says true. */
    data class Action(
        @StringRes val title: Int,
        val detail: Flow<String?>,
        val shown: Flow<Boolean> = flowOf(true),
        val run: suspend ActionScope.() -> Unit,
    ) : SettingItem
}

/** What an [SettingItem.Action] may do outside its section. */
interface ActionScope {
    /** Goes to [route]; with [clearBackStack] nothing before it remains, in no tab either, so Back there leaves the app. */
    fun navigate(route: Route, clearBackStack: Boolean)

    /** Asks before something that cannot be undone (signing a person out); true when confirmed. Where nothing can ask: no. */
    suspend fun confirm(title: String, message: String, action: String): Boolean = false
}
