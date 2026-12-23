package io.github.andrianleah.xtratv.design

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * `runCatching` around a suspending call also catches the cancellation, and the coroutine goes on after its screen is
 * gone: a failure that only gives a default goes through `quietly` (`core/model`). `core/network` hands a result on, and
 * `core/adblock` stays as upstream has it.
 */
class FailuresTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    @Test
    fun nothingCatchesACancellationByAccident() {
        val modules = listOf(File(root, "app")) + listOf("core", "feature").flatMap { File(root, it).listFiles().orEmpty().toList() }
        val found = modules.filter { it.name != "adblock" && it.name != "network" }.flatMap { module ->
            File(module, "src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line -> if ("runCatching {" in line) "${file.relativeTo(root).invariantSeparatorsPath}:${i + 1}" else null }
            }.toList()
        }
        assertEquals("Use quietly instead of runCatching:", emptyList<String>(), found)
    }
}
