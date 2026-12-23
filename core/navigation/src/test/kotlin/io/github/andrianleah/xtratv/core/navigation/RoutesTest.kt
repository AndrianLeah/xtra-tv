package io.github.andrianleah.xtratv.core.navigation

import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * No route carries an enum. Navigation finds an enum argument's class by its name, the source's (`Class.forName` of its
 * serial name); R8 renames the class in the release build, so the graph fails to build at start there, and only there.
 * An enum goes as its name, a String (`PlayerRoute.arrivedFrom`, `SearchAllRoute.group`).
 */
class RoutesTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "settings.gradle.kts").exists() }

    /** Every `@Serializable` class and object declared in Routes.kt, where every route lives: found, never listed by hand. */
    private val routes: List<String> by lazy {
        val source = File(root, "core/navigation/src/main/kotlin/io/github/andrianleah/xtratv/core/navigation/Routes.kt").readText()
        Regex("""@Serializable\s+(?:data\s+)?(?:class|object)\s+(\w+)""").findAll(source).map { it.groupValues[1] }.toList()
    }

    /** The arguments of [descriptor] whose own descriptor, or one inside it (a list's items), is an enum's, as `route.argument`. */
    private fun enums(path: String, descriptor: SerialDescriptor, seen: MutableSet<String> = mutableSetOf()): List<String> {
        if (!seen.add(descriptor.serialName)) return emptyList()
        return (0 until descriptor.elementsCount).flatMap { i ->
            val element = descriptor.getElementDescriptor(i)
            val where = "$path.${descriptor.getElementName(i)}"
            if (element.kind == SerialKind.ENUM) listOf("$where (${element.serialName})") else enums(where, element, seen)
        }
    }

    @Test
    fun noRouteCarriesAnEnum() {
        assertTrue("routes found: $routes", routes.containsAll(listOf("SearchAllRoute", "PlayerRoute", "FollowingRoute")))
        val found = routes.flatMap { name ->
            val route = Class.forName("io.github.andrianleah.xtratv.core.navigation.$name")
            enums(name, serializer(route).descriptor)
        }
        assertEquals("A route's enum argument goes as its name, a String: R8 renames enum classes. Enums found:", emptyList<String>(), found)
    }

    /** Whatever navigates takes a [Route]: a screen left out of it could not be opened. */
    @Test
    fun everyRouteIsARoute() {
        val others = routes.filterNot { Route::class.java.isAssignableFrom(Class.forName("io.github.andrianleah.xtratv.core.navigation.$it")) }
        assertEquals(emptyList<String>(), others)
    }
}
