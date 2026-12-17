package io.github.andrianleah.xtratv.feature.category

import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.settings.ChoiceSetting
import io.github.andrianleah.xtratv.core.settings.enumChoice
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/*
 * A category's choices, remembered per person and the same for every category; saved under keys that must never be
 * renamed. The languages are every list's ([io.github.andrianleah.xtratv.core.settings.StreamLanguagesSetting]).
 */

/** The order of a category's live streams. */
val CategoryOrderSetting: ChoiceSetting<StreamOrder> =
    enumChoice("category_order", DesignR.string.designsystem_order, StreamOrder.MostViewers) { it.label }

/** The kind of a category's videos. */
val CategoryVideoTypeSetting: ChoiceSetting<VideoType> =
    enumChoice("category_video_type", DesignR.string.designsystem_type, VideoType.Archive) { it.label }

/** The order of a category's videos. */
val CategoryVideoOrderSetting: ChoiceSetting<VideoOrder> =
    enumChoice("category_video_order", DesignR.string.designsystem_order, VideoOrder.Newest) { it.label }

/** The period of a category's clips. */
val CategoryClipPeriodSetting: ChoiceSetting<ClipPeriod> =
    enumChoice("category_clip_period", DesignR.string.designsystem_period, ClipPeriod.LastWeek) { it.label }
