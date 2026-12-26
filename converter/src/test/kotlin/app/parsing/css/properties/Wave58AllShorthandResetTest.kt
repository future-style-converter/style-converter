package app.parsing.css.properties

import app.irmodels.properties.color.ColorProperty
import app.irmodels.properties.global.AllProperty
import app.irmodels.properties.typography.DirectionProperty
import app.irmodels.properties.typography.UnicodeBidiProperty
import app.parsing.css.CssPropertyValue
import kotlin.test.Test
import kotlin.test.assertEquals

/** Wave 58 L34: what `all` overrides does not reach the wire. */
class Wave58AllShorthandResetTest {

    private fun types(vararg declarations: Pair<String, String>) =
        PropertiesParser.parse(linkedMapOf(*declarations).mapValues { CssPropertyValue(it.value) }).map { it::class }

    @Test
    fun allDropsWhatWasDeclaredBeforeItExceptTheBidiPair() {
        // WPT css-cascade/all-prop-001, `.test`
        assertEquals(
            listOf(DirectionProperty::class, UnicodeBidiProperty::class, AllProperty::class),
            types(
                "direction" to "rtl", "unicode-bidi" to "bidi-override", "border" to "solid red",
                "color" to "red", "float" to "left", "display" to "list-item", "width" to "0.5em", "margin" to "10em", "all" to "initial",
            ),
        )
    }

    @Test
    fun laterDeclarationsAndAnInvalidAllAreKept() {
        // WPT css-cascade/all-prop-initial-color
        assertEquals(listOf(AllProperty::class, ColorProperty::class), types("all" to "initial", "color" to "green"))
        assertEquals(2, types("color" to "red", "all" to "none").size)
    }
}
