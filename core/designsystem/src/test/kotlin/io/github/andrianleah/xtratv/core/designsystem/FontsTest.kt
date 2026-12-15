package io.github.andrianleah.xtratv.core.designsystem

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.io.File

/** The bundled fonts as files: what they claim to draw, Android does not draw with its own. */
class FontsTest {
    private fun font(name: String) = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/$name.ttf"))

    /**
     * Rethink Sans has one Cyrillic letter and no other, with the capital's shape for the small one too ("РЯдом"): taken
     * out of the files, so Cyrillic is all Android's.
     */
    @Test
    fun cyrillicIsLeftToAndroid() {
        for (name in listOf("rethink_sans_medium", "rethink_sans_semibold", "rethink_sans_bold", "bricolage_grotesque_bold")) {
            val font = font(name)
            for (letter in 'Ѐ'..'ӿ') assertFalse("$name draws $letter", font.canDisplay(letter))
        }
    }

    @Test
    fun theLatinAlphabetsAreThere() {
        for (name in listOf("rethink_sans_medium", "rethink_sans_semibold", "rethink_sans_bold", "bricolage_grotesque_bold")) {
            val font = font(name)
            for (letter in "ñçãõéèêëïîôûùœßäöüÄÖÜąćęłńóśźżĄĆĘŁŃÓŚŹŻğışİĞŞ¿¡«»„“”’…·→") {
                if (letter != '→') assertTrue("$name lacks $letter", font.canDisplay(letter))
            }
        }
    }
}
