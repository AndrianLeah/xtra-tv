package io.github.andrianleah.xtratv.feature.browse

import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.settings.ChoiceSetting
import io.github.andrianleah.xtratv.core.settings.enumChoice
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/** The order of Browse's live streams, remembered per person; saved under a key that must never be renamed. */
val BrowseOrderSetting: ChoiceSetting<StreamOrder> =
    enumChoice("browse_order", DesignR.string.designsystem_order, StreamOrder.MostViewers) { it.label }
