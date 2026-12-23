package io.github.andrianleah.xtratv.core.settings

import androidx.annotation.StringRes

/**
 * A value kept on the TV under [key] (never rename one: saved values would be lost), [default] until it is set.
 * One that Settings shows as a row is a [Setting]; one that something else edits is a plain [SavedText].
 */
sealed interface StoredValue<T> {
    val key: String
    val default: T

    /** Whose value it is: the person watching (the default), or the TV's (Plan 8). */
    val scope: SettingScope
}

/** A value saved as [encode]'s text; text [decode] does not know gives the default. */
open class SavedText<T>(
    override val key: String,
    override val default: T,
    val encode: (T) -> String,
    val decode: (String) -> T?,
    override val scope: SettingScope = SettingScope.Person,
) : StoredValue<T>

/** A stored value with a row in Settings, under [title]. How it is edited follows from its type: a switch flips, a choice moves to its next value. */
sealed interface Setting<T> : StoredValue<T> {
    @get:StringRes
    val title: Int
}

/** A setting belongs to the person watching, or to the TV whoever watches (the automatic update switch). */
enum class SettingScope { Person, Device }

class SwitchSetting(
    override val key: String,
    @StringRes override val title: Int,
    override val default: Boolean,
    override val scope: SettingScope = SettingScope.Person,
) : Setting<Boolean>

/** A value among [options], each shown with [label] and saved as text. */
class ChoiceSetting<T>(
    key: String,
    @StringRes override val title: Int,
    default: T,
    val options: List<T>,
    val label: (T) -> Int,
    encode: (T) -> String,
    decode: (String) -> T?,
    scope: SettingScope = SettingScope.Person,
) : SavedText<T>(key, default, encode, decode, scope), Setting<T> {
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
