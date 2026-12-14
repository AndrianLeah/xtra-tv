package io.github.andrianleah.xtratv.feature.update

import io.github.andrianleah.xtratv.core.settings.SettingScope
import io.github.andrianleah.xtratv.core.settings.SwitchSetting

object UpdateSettings {
    /** Ask GitHub for a newer release each time the app starts. The installed app is one for the whole TV: the TV's choice. */
    val auto = SwitchSetting("update.auto", R.string.update_auto, true, scope = SettingScope.Device)
}
