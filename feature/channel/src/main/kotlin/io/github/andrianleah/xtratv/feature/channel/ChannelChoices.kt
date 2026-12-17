package io.github.andrianleah.xtratv.feature.channel

import io.github.andrianleah.xtratv.core.designsystem.label
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.settings.ChoiceSetting
import io.github.andrianleah.xtratv.core.settings.enumChoice
import io.github.andrianleah.xtratv.core.designsystem.R as DesignR

/*
 * A channel's choices, remembered per person and the same for every channel; saved under keys that must never be
 * renamed. A channel has no languages.
 */

/** The kind of a channel's videos. */
val ChannelVideoTypeSetting: ChoiceSetting<VideoType> =
    enumChoice("channel_video_type", DesignR.string.designsystem_type, VideoType.Archive) { it.label }

/** The order of a channel's videos. */
val ChannelVideoOrderSetting: ChoiceSetting<VideoOrder> =
    enumChoice("channel_video_order", DesignR.string.designsystem_order, VideoOrder.Newest) { it.label }

/** The period of a channel's clips. */
val ChannelClipPeriodSetting: ChoiceSetting<ClipPeriod> =
    enumChoice("channel_clip_period", DesignR.string.designsystem_period, ClipPeriod.LastWeek) { it.label }
