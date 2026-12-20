package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Method

/** docs/design-system.md is the single source of every token; this keeps the code equal to it. */
class TokensTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    /** The rows of the tables under a `##` heading, as lists of cells with their backticks removed. */
    private fun rows(heading: String): List<List<String>> {
        val lines = File(root, "docs/design-system.md").readLines()
        val start = lines.indexOfFirst { it.startsWith("## $heading") }
        assertTrue("no section $heading", start >= 0)
        return lines.drop(start + 1).takeWhile { !it.startsWith("## ") }
            .filter { it.startsWith("|") }
            .map { line -> line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim().replace("`", "") } }
            .filterNot { cells -> cells.first() in setOf("Role", "Token", "Step") || cells.first().startsWith("---") }
    }

    private fun color(hex: String): Color {
        val v = hex.removePrefix("#")
        require(v.length == 6 || v.length == 8) { "not a colour: $hex" }
        val rgb = v.take(6).toLong(16)
        val alpha = if (v.length == 8) v.drop(6).toLong(16) else 0xFF
        return Color(((alpha shl 24) or rgb).toInt())
    }

    /** `surface-container-high` or `switch/thumb-on` as `surfaceContainerHigh` or `switchThumbOn`. */
    private fun camel(name: String): String =
        name.split('-', '/').filter { it.isNotEmpty() }.mapIndexed { i, part -> if (i == 0) part else part.replaceFirstChar { it.uppercase() } }.joinToString("")

    /** The getters of an object by property name; Kotlin mangles those of value classes (`getPage-D9Ej5fM`). */
    private fun getters(target: Any): Map<String, Method> =
        target.javaClass.methods.filter { it.name.startsWith("get") && it.parameterCount == 0 && it.name != "getClass" }
            .associateBy { it.name.removePrefix("get").substringBefore('-').replaceFirstChar { c -> c.lowercase() } }

    private fun colorOf(target: Any, name: String): Color {
        val getter = getters(target)[name] ?: error("${target.javaClass.simpleName} has no $name")
        return Color((getter.invoke(target) as Long).toULong())
    }

    private fun dpOf(target: Any, name: String): Dp {
        val getter = getters(target)[name] ?: error("${target.javaClass.simpleName} has no $name")
        return (getter.invoke(target) as Float).dp
    }

    private fun assertColor(expected: Color, actual: Color, what: String) =
        assertEquals("$what: expected %08X".format(expected.toArgb()), expected.toArgb(), actual.toArgb())

    @Test
    fun everyColorRoleMatches() {
        val roles = rows("md.sys.color")
        assertEquals(37, roles.size)
        // Compose's ColorScheme has no `shadow` role: its shadows are drawn black, which is the docs' value.
        roles.filter { it[0] != "shadow" }.forEach { (role, value) -> assertColor(color(value), colorOf(XtraColorScheme, camel(role)), role) }
        assertEquals(Color(0xFF000000).toArgb(), color(roles.first { it[0] == "shadow" }[1]).toArgb())
    }

    @Test
    fun everyXtraColorMatches() {
        val colours = rows("xtra.color").filter { it.first().startsWith("xtra.color.") }
        colours.forEach { (token, value) ->
            val name = token.removePrefix("xtra.color.")
            if (name.startsWith("people/")) {
                assertColor(color(value), XtraTheme.colors.people[name.substringAfter('/').toInt()], token)
            } else {
                assertColor(color(value), colorOf(XtraTheme.colors, camel(name)), token)
            }
        }
        assertEquals(5, XtraTheme.colors.people.size)
    }

    @Test
    fun theKeysAndTheFocusTonesMatch() {
        val keys = rows("md.ref.palette").associate { it[0] to color(it[1]) }
        assertColor(keys.getValue("md.ref.palette.primary-key"), XtraTheme.palette.primaryKey, "primary-key")
        assertColor(keys.getValue("md.ref.palette.tertiary-key"), XtraTheme.palette.tertiaryKey, "tertiary-key")
        assertEquals(focusTones(XtraTheme.palette.primaryKey), AccentTones)
        assertEquals(AccentTones, XtraTheme.focus(XtraTheme.palette.primaryKey))
    }

    private fun style(typography: Typography, role: String) =
        Typography::class.java.getMethod("get" + camel(role).replaceFirstChar { it.uppercase() }).invoke(typography) as androidx.compose.ui.text.TextStyle

    @Test
    fun everyTypeRoleMatches() {
        val roles = rows("md.sys.typescale").filter { !it.first().startsWith("xtra.") }
        assertEquals(15, roles.size)
        roles.forEach { (role, font, weight, sizeLine, tracking) ->
            val actual = style(XtraTypography, role)
            val (size, line) = sizeLine.split("/").map { it.trim().toInt() }
            assertEquals("$role family", if (font.startsWith("Bricolage")) Bricolage else Rethink, actual.fontFamily)
            assertEquals("$role weight", mapOf("Bold" to FontWeight.Bold, "SemiBold" to FontWeight.SemiBold, "Medium" to FontWeight.Medium).getValue(weight), actual.fontWeight)
            assertEquals("$role size", size.pxSp, actual.fontSize)
            assertEquals("$role line", line.pxSp, actual.lineHeight)
            assertEquals("$role tracking", tracking.removeSuffix("px").trim().replace("+", "").toFloat().pxSp, actual.letterSpacing)
        }
    }

    @Test
    fun theFourXtraTypeStylesMatch() {
        val rows = rows("md.sys.typescale").filter { it.first().startsWith("xtra.typescale.") }.associateBy { it.first() }
        assertEquals(4, rows.size)
        val initial = XtraTheme.type.initial(100.dp)
        assertEquals(46f, initial.fontSize.value, 0.001f)
        assertEquals(Bricolage, initial.fontFamily)
        assertEquals(FontWeight.Bold, initial.fontWeight)
        assertEquals(44.pxSp, XtraTheme.type.numeral.fontSize)
        assertEquals(52.pxSp, XtraTheme.type.numeral.lineHeight)
        assertEquals(Bricolage, XtraTheme.type.numeral.fontFamily)
        val search = XtraTheme.type.search
        assertEquals(34.pxSp, search.fontSize)
        assertEquals(44.pxSp, search.lineHeight)
        assertEquals(Rethink, search.fontFamily)
        assertEquals(FontWeight.Medium, search.fontWeight)
        val chat = XtraTheme.type.chat(26)
        assertEquals(26.pxSp, chat.fontSize)
        assertEquals(Rethink, chat.fontFamily)
        assertEquals(FontWeight.Medium, chat.fontWeight)
    }

    @Test
    fun everyCornerMatches() {
        val shapes = mapOf(
            "extra-small" to XtraShapes.extraSmall, "small" to XtraShapes.small, "medium" to XtraShapes.medium, "large" to XtraShapes.large,
            "large-increased" to XtraShapes.largeIncreased, "extra-large" to XtraShapes.extraLarge,
            "extra-large-increased" to XtraShapes.extraLargeIncreased, "extra-extra-large" to XtraShapes.extraExtraLarge,
        )
        val density = Density(1f)
        rows("md.sys.shape.corner").forEach { (step, px) ->
            when (step) {
                "none" -> assertEquals(0, px.toInt())
                "full" -> assertTrue(px.startsWith("full"))
                else -> {
                    val shape = shapes.getValue(step)
                    val size = Size(1000f, 1000f)
                    listOf(shape.topStart, shape.topEnd, shape.bottomStart, shape.bottomEnd).forEach {
                        assertEquals(step, px.toInt().px.value, it.toPx(size, density) / density.density, 0.001f)
                    }
                }
            }
        }
        assertEquals(8, shapes.size)
    }

    @Test
    fun everySpaceMatches() {
        val roles = rows("xtra.space (4 px grid)")
        assertEquals(133, roles.size)
        roles.forEach { (token, px) -> assertEquals(token, px.toInt().px, dpOf(XtraTheme.space, camel(token.removePrefix("xtra.space.")))) }
        val steps = File(root, "docs/design-system.md").readLines().first { it.startsWith("Steps: ") }
        Regex("`step/(\\d+)` = (\\d+)").findAll(steps).toList().also { assertEquals(14, it.size) }
            .forEach { assertEquals("step/${it.groupValues[1]}", it.groupValues[2].toInt().px, XtraTheme.space.step(it.groupValues[1].toInt())) }
    }

    @Test
    fun everySizeMatches() {
        val roles = rows("xtra.size")
        assertEquals(94, roles.size)
        roles.forEach { (token, px) -> assertEquals(token, px.toInt().px, dpOf(XtraTheme.size, camel(token.removePrefix("xtra.size.")))) }
    }

    @Test
    fun everyOpacityMatches() {
        val roles = rows("xtra.opacity")
        assertEquals(5, roles.size)
        roles.forEach { (token, value) ->
            val getter = getters(XtraTheme.opacity)[camel(token.removePrefix("xtra.opacity."))] ?: error("no $token")
            assertEquals(token, value.toFloat(), getter.invoke(XtraTheme.opacity) as Float, 0f)
        }
        assertEquals(setOf("lost", "codeFaded", "qrFaded", "personLost", "working"), getters(XtraTheme.opacity).keys)
    }

    @Test
    fun everyEffectIsDocumented() {
        assertEquals(listOf("xtra.effect.cursed"), rows("xtra.effect").map { it.first() })
        val _ = EmoteEffects.cursed
    }

    @Test
    fun nothingExtra() {
        val colours = rows("xtra.color").map { camel(it.first().removePrefix("xtra.color.").substringBefore('/')) }.toSet()
        val spaces = rows("xtra.space (4 px grid)").map { camel(it.first().removePrefix("xtra.space.")) }.toSet()
        val sizes = rows("xtra.size").map { camel(it.first().removePrefix("xtra.size.")) }.toSet()
        assertEquals(emptySet<String>(), getters(XtraTheme.colors).keys - colours)
        assertEquals(emptySet<String>(), getters(XtraTheme.space).keys - spaces)
        assertEquals(emptySet<String>(), getters(XtraTheme.size).keys - sizes)
    }
}
