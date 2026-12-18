package io.github.andrianleah.xtratv.core.model

import java.time.Instant

/** The time of an ISO-8601 text ("2026-12-18T08:00:00Z"); null when there is none, it is blank or it is not a time. */
fun String?.toInstantOrNull(): Instant? = this?.let { runCatching { Instant.parse(it) }.getOrNull() }
