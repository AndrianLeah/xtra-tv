package io.github.andrianleah.xtratv.design

import org.junit.Assert.assertEquals
import org.junit.Test

/** The matcher behind [DesignSystemTest]: what counts as a value written by hand, and what does not. */
class HandWrittenValuesTest {
    private fun found(code: String) = handWrittenValues(code).map { it.what }

    @Test
    fun colours() {
        assertEquals(listOf("Color(0xFF34343A)"), found("val c = Color(0xFF34343A)"))
        assertEquals(listOf("Color.White"), found("val c = Color.White"))
    }

    @Test
    fun lengths() {
        assertEquals(listOf("116.px"), found("Modifier.width(116.px)"))
        assertEquals(listOf("12f.px"), found("Modifier.padding(12f.px)"))
        assertEquals(listOf(").px"), found("Modifier.offset((start + 56).px)"))
    }

    @Test
    fun textStyles() {
        assertEquals(listOf("TextStyle("), found("val s = TextStyle(color = c)"))
        assertEquals(listOf("fontSize ="), found("fontSize = size"))
    }

    @Test
    fun shapesAndAlpha() {
        assertEquals(listOf("RoundedCornerShape("), found("clip(RoundedCornerShape(24.px))").filter { it.startsWith("Rounded") })
        assertEquals(listOf(".copy(alpha = 0.85f"), found("c.copy(alpha = 0.85f)"))
        assertEquals(listOf(".alpha(0.45f)"), found("Modifier.alpha(0.45f)"))
    }

    @Test
    fun aSpaceStepIsNeverARole() {
        assertEquals(listOf("space.step("), found("Modifier.padding(space.step(3))"))
        assertEquals(listOf("space.step("), found("Modifier.padding(XtraTheme.space.step(3))"))
        assertEquals(emptyList<String>(), found("Modifier.padding(XtraTheme.space.page)"))
        // core/designsystem is not scanned (DesignSystemTest), and defines the function: its declaration is no call.
        assertEquals(emptyList<String>(), found("fun step(n: Int): Dp = size"))
    }

    @Test
    fun reportsTheLine() {
        val findings = handWrittenValues("a\n\nval c = Color.Red\n")
        assertEquals(listOf(3), findings.map { it.line })
    }

    @Test
    fun tokensAreNotFindings() {
        val code = """
            Modifier.padding(XtraTheme.space.page)
            Text(style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Modifier.size(XtraTheme.size.avatarCard * 2).clip(MaterialTheme.shapes.large)
            val c = Color.Transparent
            Modifier.alpha(if (on) a else b)
            Modifier.alpha(progress)
            Text("x", maxLines = 1)
            val i = items[0]
            tween(durationMillis = 300)
            delay(1500)
            val v = XtraTheme.colors.text.copy(alpha = fade)
        """.trimIndent()
        assertEquals(emptyList<String>(), found(code))
    }

    @Test
    fun commentsAndStringsAreNotCode() {
        val code = """
            // a 116.px gap and Color.White
            /* TextStyle(
               fontSize = 12
               /* nested Color.Red */ */
            val s = "116.px and Color(0xFF000000)"
            val t = ${"\"\"\""}
                Color.White
            ${"\"\"\""}
            val q = '"'
            val ok = 1
        """.trimIndent()
        assertEquals(emptyList<String>(), found(code))
    }

    @Test
    fun codeAfterAStringOrCommentIsStillScanned() {
        assertEquals(listOf("8.px"), found("val a = \"x\" + 8.px // 9.px"))
        assertEquals(listOf("Color.Red"), found("/* c */ val a = Color.Red"))
    }
}

data class Finding(val line: Int, val what: String)

/** One pattern per kind of hand-written value. */
private val handWritten = listOf(
    Regex("""\bColor\(\s*0x[0-9A-Fa-f_]+\)?"""), // Color(0xFF34343A)
    Regex("""\bColor\.(?!Transparent\b)[A-Z]\w*"""), // Color.White
    Regex("""\b\d[\d_]*(?:\.\d+)?f?\.(?:px|pxSp|dp|sp)\b"""), // 116.px, 12f.px, 1.5.dp
    Regex("""\)\.(?:px|pxSp|dp|sp)\b"""), // (start + 56).px
    Regex("""\bspace\.step\("""), // a step is never a role: space.step(3), XtraTheme.space.step(3)
    Regex("""\bTextStyle\("""),
    Regex("""\bfontSize\s*="""),
    Regex("""\bRoundedCornerShape\("""),
    Regex("""\.copy\(\s*alpha\s*=\s*\d[\d.]*f?"""), // .copy(alpha = 0.85f), not a variable
    Regex("""\.alpha\(\s*\d[\d.]*f?\s*\)"""), // .alpha(0.45f), not a variable
)

/** The hand-written values in a Kotlin source, by line; comments and string literals are not code. */
internal fun handWrittenValues(source: String): List<Finding> =
    blankCommentsAndStrings(source).lineSequence().withIndex().flatMap { (index, line) ->
        handWritten.flatMap { kind -> kind.findAll(line).map { Finding(index + 1, it.value.trim()) } }
    }.toList()

/** The source with comments and string/char literals replaced by spaces, line breaks kept. */
private fun blankCommentsAndStrings(s: String): String {
    val out = StringBuilder(s.length)
    var i = 0
    fun blank(c: Char) = out.append(if (c == '\n') '\n' else ' ')
    while (i < s.length) {
        when {
            s.startsWith("//", i) -> while (i < s.length && s[i] != '\n') { blank(s[i]); i++ }
            s.startsWith("/*", i) -> {
                var depth = 0
                do {
                    if (s.startsWith("/*", i)) { depth++; out.append("  "); i += 2 }
                    else if (s.startsWith("*/", i)) { depth--; out.append("  "); i += 2 }
                    else { blank(s[i]); i++ }
                } while (depth > 0 && i < s.length)
            }
            s.startsWith("\"\"\"", i) -> {
                out.append("   "); i += 3
                while (i < s.length && !s.startsWith("\"\"\"", i)) { blank(s[i]); i++ }
                if (i < s.length) { out.append("   "); i += 3 }
            }
            s[i] == '"' || s[i] == '\'' -> {
                val quote = s[i]
                out.append(' '); i++
                while (i < s.length && s[i] != quote && s[i] != '\n') {
                    if (s[i] == '\\' && i + 1 < s.length) { out.append("  "); i += 2 } else { blank(s[i]); i++ }
                }
                if (i < s.length && s[i] == quote) { out.append(' '); i++ }
            }
            else -> { out.append(s[i]); i++ }
        }
    }
    return out.toString()
}
