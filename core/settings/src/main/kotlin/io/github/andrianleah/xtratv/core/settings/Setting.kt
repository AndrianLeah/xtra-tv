package io.github.andrianleah.xtratv.core.settings

import androidx.annotation.StringRes

/**
 * One option: the [key] it is saved under (never rename one: saved values would be lost), its title and its default.
 * How it is edited follows from its type: a switch flips, a choice moves to its next value.
 */
sealed interface Setting<T> {
    val key: String

    @get:StringRes
    val title: Int
    val default: T

    /** Whose value it is: the person watching (the default), or the TV's (Plan 8). */
    val scope: SettingScope
}

/** A setting belongs to the person watching, or to the TV whoever watches (the automatic update switch). */
enum class SettingScope { Person, Device }

class SwitchSetting(
    override val key: String,
    @StringRes override val title: Int,
    override val default: Boolean,
    override val scope: SettingScope = SettingScope.Person,
) : Setting<Boolean>

/** A value among [options], shown with [label] and saved as [encode]'s text; text [decode] does not know gives the default. */
class ChoiceSetting<T>(
    override val key: String,
    @StringRes override val title: Int,
    override val default: T,
    val options: List<T>,
    val label: (T) -> Int,
    val encode: (T) -> String,
    val decode: (String) -> T?,
    override val scope: SettingScope = SettingScope.Person,
) : Setting<T> {
    /** The option after [value], wrapping round to the first. */
    fun next(value: T): T = options[(options.indexOf(value) + 1).mod(options.size)]
}

/** A choice among every constant of [default]'s enum, saved by name. */
fun <E : Enum<E>> enumChoice(
    key: String,
    @StringRes title: Int,
    default: E,
    scope: SettingScope = SettingScope.Person,
    label: (E) -> Int,
): ChoiceSetting<E> {
    val values = checkNotNull(default.declaringJavaClass.enumConstants) { "an enum always has constants" }.toList()
    return ChoiceSetting(key, title, default, values, label, { it.name }, { name -> values.firstOrNull { it.name == name } }, scope)
}
