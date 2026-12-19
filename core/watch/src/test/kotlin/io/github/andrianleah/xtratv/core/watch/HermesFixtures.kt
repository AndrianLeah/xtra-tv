package io.github.andrianleah.xtratv.core.watch

/** A Hermes message as Twitch sends it, from the test resources' `hermes` folder. */
internal fun fixture(name: String): String =
    requireNotNull(object {}.javaClass.classLoader!!.getResourceAsStream("hermes/$name")) { "no fixture $name" }.readBytes().decodeToString()
