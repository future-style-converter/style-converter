package app.parsing.css.properties.shorthands

import app.parsing.css.CssPropertyValue
import app.parsing.css.properties.PropertiesParser
import kotlin.test.Test
import kotlin.test.assertEquals

/** A shorthand takes back what was declared before it (css-cascade-5 §2.2). */
class Wave60ShorthandResetTest {
    private fun after(vararg declared: Pair<String, String>, shorthand: Pair<String, String>): List<String> {
        val map = linkedMapOf(*declared)
        val index = HashMap(declared.mapIndexed { i, d -> d.first to i }.toMap())
        val expanded = ShorthandRegistry.expand(shorthand.first, shorthand.second)
        ShorthandReset.apply(shorthand.first, expanded, map, index)
        map.putAll(expanded)
        assertEquals(map.keys - expanded.keys, index.keys - expanded.keys)
        return map.map { "${it.key}: ${it.value}" }
    }

    @Test fun `a background colour takes the weaker gradient away`() =
        assertEquals(listOf("height: 20px", "background-color: #9c9"),
            after("height" to "20px", "background-image" to "linear-gradient(red,red)", "background-size" to "4px", shorthand = "background" to "#9c9"))

    @Test fun `a border takes the border image away and leaves its neighbours`() =
        assertEquals(listOf("border-radius: 4px"),
            after("border-image-source" to "url(a.png)", "border-radius" to "4px", shorthand = "border" to "1px solid red")
                .filter { !it.startsWith("border-top") && !it.startsWith("border-right") && !it.startsWith("border-bottom") && !it.startsWith("border-left") })

    @Test fun `a value nobody can read resets nothing`() =
        assertEquals(listOf("grid-template-areas: \"a\""),
            after("grid-template-areas" to "\"a\"", shorthand = "grid-template" to "1px / 2px / 3px"))

    @Test fun `the parser asks for it, and an image named after the shorthand stays`() {
        fun names(vararg css: Pair<String, String>) =
            PropertiesParser.parse(linkedMapOf(*css).mapValues { CssPropertyValue(it.value) }).map { it.propertyName }
        val image = "background-image" to "linear-gradient(red,red)"
        assertEquals(listOf("background-color"), names(image, "background" to "#9c9"))
        assertEquals(listOf("background-color", "background-image"), names("background" to "#9c9", image))
    }

    @Test fun `text-decoration takes back the thick red line of a weaker rule`() =
        assertEquals(listOf("text-decoration-line: underline"),
            after("text-decoration-color" to "red", "text-decoration-thickness" to "3px", shorthand = "text-decoration" to "underline"))

    @Test fun `list-style states the initial value, because an absent one would be inherited`() {
        assertEquals(listOf("list-style-type: disc", "list-style-position: inside"),
            after("list-style-type" to "square", shorthand = "list-style" to "inside"))
        assertEquals(listOf("list-style-position: inside"), after(shorthand = "list-style" to "inside"))
    }
}
