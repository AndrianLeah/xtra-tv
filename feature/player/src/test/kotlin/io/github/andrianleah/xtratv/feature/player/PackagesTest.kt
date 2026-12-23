package io.github.andrianleah.xtratv.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The player's packages point one way: `chat` imports none of the others, `shared` only `chat`, and `vod` and `clip` only
 * those two, so what the live player and past broadcasts share lives in `shared`. The live player's own files are the
 * module's root package, which only its entry (`PlayerEntry`) leaves for the other screens.
 */
class PackagesTest {
    private val module = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }
    private val sources = File(module, "feature/player/src/main/kotlin/io/github/andrianleah/xtratv/feature/player")
    private val allowed = mapOf("chat" to emptySet(), "shared" to setOf("chat"), "vod" to setOf("shared", "chat"), "clip" to setOf("shared", "chat"))

    @Test
    fun importsPointOneWay() {
        val wrong = allowed.flatMap { (name, others) ->
            val files = File(sources, name).listFiles().orEmpty()
            check(files.isNotEmpty()) { "No sources in $name" }
            files.sortedBy { it.name }.flatMap { file ->
                file.readLines().mapNotNull { line -> IMPORT.find(line)?.groupValues?.get(1) }
                    // R is the module's own; a lowercase first step is a package, anything else is in the root one.
                    .filter { it != "R" }
                    .filter { imported -> imported.substringBefore('.', missingDelimiterValue = "").let { it != name && it !in others } }
                    .map { "$name/${file.name} imports $it" }
            }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    private companion object {
        val IMPORT = Regex("""^import io\.github\.andrianleah\.xtratv\.feature\.player\.(\S+)""")
    }
}
