package io.github.andrianleah.xtratv.core.testing

import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream

/** [login]'s live stream, for a test that only tells streams apart. */
fun stream(login: String, category: String? = null): LiveStream = LiveStream(
    userId = login, login = login, displayName = login, avatarUrl = null, title = "title", category = category,
    viewers = 10, startedAt = null, previewUrl = null,
)

/** The category [name], for a test that only tells categories apart. */
fun category(name: String, viewers: Int = 1_000): Category = Category(name, name, null, viewers)
