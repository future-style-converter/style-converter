package app.parsing.css.properties.shorthands

import kotlin.test.Test
import kotlin.test.assertEquals

/** Wave 58 L19: `border: unset` resets all three longhands. */
class Wave58BorderUnsetTest {
    @Test
    fun borderUnsetResetsAllThreeLonghands() {
        // WPT css-position dialog-in-top-layer-during-transition
        val out = BorderExpander.expand("unset")
        assertEquals("none", out["border-top-style"])
        assertEquals("medium", out["border-left-width"])
        assertEquals("currentcolor", out["border-bottom-color"])
        assertEquals("none", BorderTopExpander.expand("initial")["border-top-style"])
    }
}
