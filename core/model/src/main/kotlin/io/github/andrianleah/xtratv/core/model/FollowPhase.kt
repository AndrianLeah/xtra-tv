package io.github.andrianleah.xtratv.core.model

/** Where a press on a follow button is: at rest, waiting for Twitch's answer, or just refused, when the next press tries again. */
enum class FollowPhase { Settled, Working, Failed }
