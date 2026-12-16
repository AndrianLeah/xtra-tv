package io.github.andrianleah.xtratv.design

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Nothing outside `core/designsystem` writes a colour, a length, a radius or a text style by hand, and nothing
 * calls `space.step(`: a step is never a role (`docs/design-system.md`).
 */
class DesignSystemTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    /** The findings of every module but `core/designsystem`, as `path:line what`. */
    private val findings: List<String> by lazy {
        val modules = listOf(File(root, "app")) + listOf("core", "feature").flatMap { File(root, it).listFiles().orEmpty().toList() }
        modules.filter { File(it, "src/main/kotlin").isDirectory }
            .map { it.relativeTo(root).invariantSeparatorsPath }
            .filter { it != "core/designsystem" }
            .flatMap { module ->
                File(root, "$module/src/main/kotlin").walkTopDown().filter { it.isFile && it.extension == "kt" }.sortedBy { it.path }.flatMap { file ->
                    val path = file.relativeTo(root).invariantSeparatorsPath
                    handWrittenValues(file.readText()).map { "$path:${it.line} ${it.what}" }
                }.toList()
            }
    }

    @Test
    fun noHandWrittenValues() {
        assertTrue("Hand-written values outside core/designsystem; use MaterialTheme and XtraTheme:\n" + findings.joinToString("\n"), findings.isEmpty())
    }
}
