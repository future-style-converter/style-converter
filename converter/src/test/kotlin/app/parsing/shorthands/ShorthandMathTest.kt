package app.parsing.shorthands

import app.parsing.css.properties.longhands.layout.grid.GridRowStartPropertyParser
import app.parsing.css.properties.longhands.PropertyParserRegistry
import app.parsing.css.properties.shorthands.AnimationExpander
import app.parsing.css.properties.shorthands.ColumnsExpander
import app.parsing.css.properties.shorthands.FlexExpander
import app.parsing.css.properties.shorthands.TransitionExpander
import app.irmodels.properties.layout.grid.GridLine
import app.irmodels.properties.layout.grid.GridRowStartProperty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** A math function in a shorthand goes where its TYPE belongs (css-values-4 §10.2), and to a longhand that takes it. */
class ShorthandMathTest {

    @Test
    fun `times and counts of an animation`() {
        val a = AnimationExpander.expand("spin calc(1s + 1s) linear calc(100ms * 2) calc(1 + 2), 1s max(1s, 20ms) turn")
        assertEquals("spin, turn", a["animation-name"])
        assertEquals("calc(1s + 1s), 1s", a["animation-duration"])
        assertEquals("calc(100ms * 2), max(1s, 20ms)", a["animation-delay"])
        assertEquals("calc(1 + 2), 1", a["animation-iteration-count"])
    }

    @Test
    fun `times of a transition`() {
        val t = TransitionExpander.expand("opacity calc(0.2s + 0.1s) cubic-bezier(0.1, 0.2, 0.3, 1) calc(1s / 10), all 1s")
        assertEquals("opacity, all", t["transition-property"])
        assertEquals("calc(0.2s + 0.1s), 1s", t["transition-duration"])
        assertEquals("calc(1s / 10), 0s", t["transition-delay"])
    }

    @Test
    fun `flex and columns tell a number from a size`() {
        assertEquals(mapOf("flex-grow" to "calc(1 + 1)", "flex-shrink" to "1", "flex-basis" to "0%"), FlexExpander.expand("calc(1 + 1)"))
        assertEquals(mapOf("flex-grow" to "1", "flex-shrink" to "1", "flex-basis" to "calc(1em + 2px)"), FlexExpander.expand("calc(1em + 2px)"))
        assertEquals(mapOf("flex-grow" to "2", "flex-shrink" to "max(1, 3)", "flex-basis" to "0%"), FlexExpander.expand("2 max(1, 3)"))
        assertEquals(mapOf("column-width" to "calc(2em + 1px)", "column-count" to "calc(1 + 1)"), ColumnsExpander.expand("calc(1 + 1) calc(2em + 1px)"))
    }

    @Test
    fun `a grid line is a number, not a name`() {
        fun start(text: String) = (GridRowStartPropertyParser.parse(text) as GridRowStartProperty).value
        assertEquals(GridLine.LineNumber(2), start("calc(1 + 1)"))
        assertEquals(GridLine.Span(2), start("span calc(4 / 2)"))
        assertEquals(GridLine.LineName("main"), start("main"))
    }

    @Test
    fun `a number or a time is no size`() {
        for (name in listOf("font-size", "row-gap", "column-gap")) {
            for (bad in listOf("calc(2)", "calc(1s)", "min(1, 2)")) assertNull(PropertyParserRegistry.parse(name, bad), "$name: $bad")
            for (good in listOf("calc(1em + 2px)", "calc(50% + 1px)", "var(--x)", "min(1em, 2px)")) assertNotNull(PropertyParserRegistry.parse(name, good), "$name: $good")
        }
    }

    @Test
    fun `a list of times with math stays whole`() {
        for (name in listOf("animation-delay", "transition-duration", "transition-delay"))
            assertNull(PropertyParserRegistry.parse(name, "1s, calc(1s * 2), max(1s, 20ms)"), name)
    }
}
