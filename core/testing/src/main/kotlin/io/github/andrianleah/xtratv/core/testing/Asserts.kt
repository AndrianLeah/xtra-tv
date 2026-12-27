package io.github.andrianleah.xtratv.core.testing

import org.junit.Assert.assertTrue

/** [part] is somewhere in [text]; if not, the failure shows all of it. */
fun assertContains(text: String, part: String) = assertTrue("\"$part\" is not in:\n$text", part in text)
