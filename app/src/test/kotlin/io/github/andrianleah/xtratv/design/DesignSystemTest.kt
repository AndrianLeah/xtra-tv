package io.github.andrianleah.xtratv.design

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Nothing outside `core/designsystem` writes a colour, a length, a radius or a text style by hand
 * (`docs/design-system.md`). The modules in [pending] still do; each later task empties one, and
 * the list goes away when it is empty.
 */
class DesignSystemTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    /** The modules that still write values by hand. */
    private val pending = setOf(
        "core/settings", "feature/browse", "feature/channel", "feature/following", "feature/player",
        "feature/search", "feature/settings", "feature/signin", "feature/update",
    )

    /** Module path (`app`, `core/settings`) to its findings as `path:line what`. */
    private val findingsByModule: Map<String, List<String>> by lazy {
        val modules = listOf(File(root, "app")) + listOf("core", "feature").flatMap { File(root, it).listFiles().orEmpty().toList() }
        modules.filter { File(it, "src/main/kotlin").isDirectory }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it != "core/designsystem" }
            .associateWith { module ->
                File(root, "$module/src/main/kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.sortedBy { it.path }.flatMap { file ->
                    val path = file.relativeTo(root).invariantSeparatorsPath
                    handWrittenValues(file.readText()).map { "$path:${it.line} ${it.what}" }
                }.toList()
            }
    }

    @Test
    fun noHandWrittenValues() {
        val lines = findingsByModule.filterKeys { it !in pending }.values.flatten()
        assertTrue("Hand-written values outside core/designsystem; use MaterialTheme and XtraTheme:\n" + lines.joinToString("\n"), lines.isEmpty())
    }

    @Test
    fun pendingIsHonest() {
        val clean = pending.filter { findingsByModule[it].isNullOrEmpty() }
        assertTrue("These modules have no hand-written values left; remove them from pending: $clean", clean.isEmpty())
    }
}
