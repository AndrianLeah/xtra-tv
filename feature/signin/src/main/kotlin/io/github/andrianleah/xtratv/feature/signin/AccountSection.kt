package io.github.andrianleah.xtratv.feature.signin

import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.settings.SettingItem
import io.github.andrianleah.xtratv.core.settings.SettingsSection
import io.github.andrianleah.xtratv.core.twitch.CurrentUserSource
import io.github.andrianleah.xtratv.core.twitch.TokenStore
import kotlinx.coroutines.flow.flow
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** Settings → Account: who is signed in, and Sign out (back to Sign in, with nothing to go back to). */
fun accountSection(tokens: TokenStore, user: CurrentUserSource) = SettingsSection(
    id = "account",
    title = R.string.account_title,
    icon = DesignR.drawable.ic_account,
    order = 10,
    items = listOf(
        SettingItem.Action(R.string.account_signed_in_as, detail = flow { emit(runCatching { user.currentUser() }.getOrNull()) }) { },
        SettingItem.Action(R.string.account_sign_out, detail = flow { emit(null) }) {
            tokens.clear()
            navigate(SignInRoute, clearBackStack = true)
        },
    ),
)
