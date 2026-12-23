package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.accounts.AtStart
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.accounts.leaveRoom
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.WhoRoute
import io.github.andrianleah.xtratv.core.settings.AppStrings
import io.github.andrianleah.xtratv.core.settings.SectionShape
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** A person's name as shown: their Twitch name, or login until Twitch has said (the person moved over from 0.2). */
internal fun Person.name(): String = displayName ?: login ?: ""

/**
 * Settings → Account (mockup "Settings — Account, several people"): who is watching (from the people list, no network),
 * Add person, At start (ask, or always open as one person) and Sign out of the person watching, after asking.
 */
fun accountSection(people: People, strings: AppStrings) = SettingsSection(
    id = "account",
    title = R.string.account_title,
    icon = DesignR.drawable.ic_account,
    order = 10,
    colour = 1,
    shape = SectionShape.Clover4,
    items = listOf(
        SettingItem.Action(R.string.account_signed_in_as, detail = people.current.map { it?.name() }) { },
        // The TV holds at most MAX_PEOPLE: with that many, there is no one more to add.
        SettingItem.Action(R.string.account_add_person, detail = flowOf(null), shown = people.all.map { it.leaveRoom() }) {
            navigate(SignInRoute(back = true), clearBackStack = false)
        },
        SettingItem.Action(
            R.string.account_at_start,
            detail = combine(people.atStart, people.all, strings.locale) { choice, all, _ ->
                when (choice) {
                    AtStart.Ask -> strings.get(R.string.account_at_start_ask)
                    is AtStart.OpenAs -> all.find { it.id == choice.personId }?.let { strings.get(R.string.account_at_start_open, it.name()) }
                        ?: strings.get(R.string.account_at_start_ask)
                }
            },
        ) {
            val options = listOf<AtStart>(AtStart.Ask) + people.all.value.filterNot { it.needsSignIn }.map { AtStart.OpenAs(it.id) }
            people.setAtStart(options[(options.indexOf(people.atStart.value) + 1).mod(options.size)])
        },
        SettingItem.Action(R.string.account_sign_out, detail = flowOf(null)) {
            val person = people.current.value ?: return@Action
            val sure = confirm(
                strings.get(R.string.account_sign_out_title, person.name()),
                strings.get(R.string.account_sign_out_body),
                strings.get(R.string.account_sign_out),
            )
            if (!sure) return@Action
            people.remove(person.id)
            // The start rule decides what follows, with nothing behind: never a Following with no one.
            navigate(WhoRoute(auto = true), clearBackStack = true)
        },
    ),
)
