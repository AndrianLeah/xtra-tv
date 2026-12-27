package io.github.andrianleah.xtratv.core.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What an error says of itself stays only where Android writes it about code alone. */
class SentencesTest {
    private fun stays(message: String) = assertEquals(message, sentence(message))

    @Test
    fun aNullReferenceSaysWhichMethodOrField() {
        stays("Attempt to invoke virtual method 'java.lang.String com.example.Card.title()' on a null object reference")
        stays("Attempt to invoke interface method 'void java.util.List.add(int, java.lang.Object[])' on a null object reference")
        stays("Attempt to read from field 'int com.example.Card\$Look.width' on a null object reference")
        stays("Attempt to write to field 'long[] com.example.Card.times' on a null object reference")
        stays("Attempt to get length of null array")
        stays("Attempt to read from null array")
    }

    @Test
    fun aNullReferenceInNewerAndroidAlsoSaysWhere() = stays(
        "Attempt to read from field 'int com.example.Card.width' on a null object reference in method 'void com.example.Row.draw(float)'",
    )

    @Test
    fun anIndexSaysWhichAndOfHowMany() {
        stays("Index: 5, Size: 3")
        stays("Index 5 out of bounds for length 3")
        stays("length=3; index=5")
        stays("length=3; index=-1")
        stays("fromIndex: 4 > toIndex: 2")
        stays("toIndex = 9")
    }

    @Test
    fun aClassThatIsAnotherSaysWhichTwo() {
        stays("java.lang.Integer cannot be cast to java.lang.String")
        stays("com.example.Card\$Look cannot be cast to kotlin.jvm.functions.Function0")
        stays("k9 cannot be cast to zn0")
        stays("java.lang.Integer cannot be cast to a")
    }

    @Test
    fun noMemoryLeftSaysHowMuchWasAskedFor() {
        stays("Failed to allocate a 8294412 byte allocation with 2097152 free bytes and 3MB until OOM")
        stays(
            "Failed to allocate a 24 byte allocation with 1048 free bytes and 1048B until OOM, target footprint 201326592, " +
                "growth limit 201326592",
        )
        stays("pthread_create (1040KB stack) failed: Try again")
    }

    @Test
    fun whatKotlinSaysOfItsOwnNamesStays() {
        stays("lateinit property player has not been initialized")
        stays("Parameter specified as non-null is null: method com.example.Card.show, parameter title")
    }

    @Test
    fun aMissingMethodSaysWhichWithoutTheFolderItLookedIn() = assertEquals("No virtual method show(I)V in class Lcom/example/Card; or its super classes", sentence(
            "No virtual method show(I)V in class Lcom/example/Card; or its super classes (declaration of 'com.example.Card' " +
                "appears in /data/app/~~aGVsbG8=/io.example-d29ybGQ=/base.apk!classes2.dex)",
        ))

    @Test
    fun whateverMayHoldAChannelATitleATokenOrAnAddressGoes() {
        val anybodys = listOf(
            "Key \"lunaplays\" was already used. If you are using LazyColumn/Row please make sure you provide a unique key for each item.",
            "Key \"40934651\" was already used",
            "No stream for «Une nuit d'orage»",
            "“Meteor shower, all night” is not a number",
            "「流星群」は見つかりません",
            "For input string: \"1.234 spettatori\"",
            "Unable to resolve host \"usher.ttvnw.net\": No address associated with hostname",
            "https://usher.ttvnw.net/api/channel/hls/lunaplays.m3u8?sig=0a1b2c&token=%7B%22user_id%22%3A40934651%7D",
            "Expected BEGIN_OBJECT but was STRING at line 1 column 1 path \$.data.user.login",
            "{\"error\":\"Unauthorized\",\"message\":\"Invalid OAuth token\"}",
            "Unexpected char 0x0a at 35 in Authorization value: OAuth abcdefghij0123456789",
            "/data/user/0/io.example/files/people/40934651/settings.preferences_pb: open failed: ENOENT (No such file or directory)",
            "java.lang.IllegalArgumentException: Navigation destination that matches route PlayerRoute/lunaplays cannot be found",
            "maya@example.com",
            "Player is accessed on the wrong thread",
            "",
        )
        anybodys.forEach { assertNull(it, sentence(it)) }
        assertNull(sentence(null))
    }

    @Test
    fun oneThatBeginsAsItMayAndGoesOnGoes() {
        assertNull(sentence("Index: 5, Size: 3 in Meteor shower, all night"))
        assertNull(sentence("Attempt to get length of null array\nMeteor shower, all night"))
        assertNull(sentence("Meteor shower, all night: Index: 5, Size: 3"))
        assertNull(sentence("Attempt to invoke virtual method 'meteor shower all night' on a null object reference"))
        assertNull(sentence("lateinit property on an empty beach has not been initialized"))
        assertNull(sentence("beach cannot be cast to rain"))
        assertNull(sentence("k9 cannot be cast to Kai"))
        assertNull(sentence("Index: 123456789012, Size: 3"))
    }
}
