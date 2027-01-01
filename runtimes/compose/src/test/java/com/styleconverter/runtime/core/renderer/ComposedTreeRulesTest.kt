package com.styleconverter.runtime.core.renderer

// Wave 58 (lane L30, U2) — the three rules of ComposedTreeRules on the pages
// that need them: css-display/display-contents-oof-001, -flex-001 and -tr-001
// of the wave57-final run, verbatim.
//
// MUST FAIL without the fix: with `applied` returning its input every test
// but the last fails.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.TableCellHug
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposedTreeRulesTest {

    private fun root(json: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(json))[1]

    private fun display(c: IRComponent) =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Display" }?.data)

    @Test
    fun `a contents element has no box to position`() {
        val c = root(OOF)
        assertEquals(listOf("Display", "BackgroundColor"), c.properties.map { it.type })
    }

    @Test
    fun `an inline flex item with children is a block, also inside a contents wrapper`() {
        val wrapper = root(FLEX).children!![1]
        assertEquals("CONTENTS", display(wrapper))
        assertEquals("BLOCK", display(wrapper.children!!.single()))
    }

    @Test
    fun `cells of contents rows share one row`() {
        val row = root(ROWS).children!!.single()
        assertEquals("TABLE_ROW", display(row))
        assertEquals(listOf("PA", "SS"), row.children!!.map { it._text })
        // The cells hug their text: filling, "PA" took the whole row and "SS" was not drawn.
        assertTrue(TableCellHug.chrome(root(ROWS), fabricatedDefault = false).hug)
    }

    @Test
    fun `the inline-blocks of bare inline boxes stand on one line`() {
        val span = root(ALL_INHERIT).children!![1]
        assertEquals(listOf("INLINE_BLOCK", "INLINE_BLOCK"), span.children!!.map(::display))
    }

    @Test
    fun `other trees keep their instances`() {
        fun box(id: String, display: String?, vararg kids: IRComponent, tag: String? = null) = IRComponent(
            id = id, name = id, _tag = tag, children = kids.toList().ifEmpty { null },
            properties = listOfNotNull(display?.let { IRProperty("Display", JsonPrimitive(it)) }))
        for (tree in listOf(
            // An inline leaf item, an inline child of a block, a table with real rows, a single cell.
            box("a", "FLEX", box("b", "INLINE")),
            box("a", "BLOCK", box("b", "INLINE", box("c", null))),
            box("t", null, box("r", null, box("x", null, tag = "td"), box("y", null, tag = "td"), tag = "tr"), tag = "table"),
            box("t", null, box("x", null, tag = "td"), tag = "table"),
            // percentage-sizing-of-table-cell-children-006: a cell with a percentage height.
            box("t", null, box("x", null, tag = "td"), box("y", null, tag = "td").let { it.copy(properties =
                listOf(IRProperty("Height", Json.parseToJsonElement("""{"type":"percentage","value":100}""")))) }, tag = "table"),
        )) assertSame(tree, ComposedTreeRules.applied(tree))
    }

    /** Wave 63, T6: CSS 2.2 §9.9.1, and css-flexbox-1 §4.3 for the items. */
    @Test
    fun `a z-index of a plain block says nothing`() {
        val z = IRProperty("ZIndex", Json.parseToJsonElement("""{"value":9}"""))
        fun word(type: String, value: String) = IRProperty(type, JsonPrimitive(value))
        fun box(id: String, vararg p: IRProperty, kid: IRComponent? = null) = IRComponent(id = id, name = id, properties = p.toList(), children = kid?.let(::listOf))
        fun levels(vararg roots: IRComponent): List<Boolean> = ComposedTreeRules.applied(roots.toList()).map { root ->
            (root.children?.single() ?: root).properties.any { it.type == "ZIndex" } }
        assertEquals("plain, relative, a child of a block, an item", listOf(false, true, false, true), levels(
            box("a", z), box("b", z, word("Position", "RELATIVE")), box("c", kid = box("d", z)), box("e", word("Display", "GRID"), kid = box("f", z))))
        val body = box("body", word("Display", "FLEX")).copy(role = "body-root")
        assertEquals("the blocks beside a flex body are its items", listOf(false, true), levels(body, box("a", z)))
    }

    private companion object {
        /** wave57-final per-test IR, verbatim. */
        const val OOF = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-oof-001__0-211","name":"wpt__css-display__display-contents-oof-001__0","properties":[],"text":"You should see the word PASS and no red below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-oof-001__1-212","name":"wpt__css-display__display-contents-oof-001__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"Position","data":"ABSOLUTE"},{"type":"Right","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"text":"PASS"}]}"""
        /** css-cascade/all-prop-002 with the display that `all: inherit` gives. */
        const val ALL_INHERIT = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-cascade__all-prop-002__0-001","name":"wpt__css-cascade__all-prop-002__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-cascade__all-prop-002__1-002","name":"wpt__css-cascade__all-prop-002__1","properties":[{"type":"Position","data":"RELATIVE"}]},{"id":"all-prop-002__1__0-003","name":"all-prop-002__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-cascade__all-prop-002__1-002"},"meta":{"role":"ws-after"}},{"id":"all-prop-002__1__1-004","name":"all-prop-002__1__1","properties":[],"slot":{"parent":"wpt__css-cascade__all-prop-002__1-002"},"meta":{"sourceTag":"span"}},{"id":"all-prop-002__1__1__0-005","name":"all-prop-002__1__1__0","properties":[{"type":"All","data":"INHERIT"},{"type":"Display","data":"INLINE"}],"slot":{"parent":"all-prop-002__1__1-004"}},{"id":"all-prop-002__1__1__0__0-006","name":"all-prop-002__1__1__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"all-prop-002__1__1__0-005"}},{"id":"all-prop-002__1__1__1-007","name":"all-prop-002__1__1__1","properties":[{"type":"All","data":"INHERIT"},{"type":"Display","data":"INLINE"}],"slot":{"parent":"all-prop-002__1__1-004"}},{"id":"all-prop-002__1__1__1__0-008","name":"all-prop-002__1__1__1__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"all-prop-002__1__1__1-007"}}]}"""
        const val FLEX = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-flex-001__0-192","name":"wpt__css-display__display-contents-flex-001__0","properties":[],"text":"Test passes if you see the word \"PASS\", with a \"0\" under the first \"S\", and no red","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-flex-001__1-193","name":"wpt__css-display__display-contents-flex-001__1","properties":[{"type":"Display","data":"FLEX"}],"text":"P","meta":{"runs":[{"text":"P "},{"child":"display-contents-flex-001__1__0"},{"text":" "},{"child":"display-contents-flex-001__1__1"},{"text":" "},{"child":"display-contents-flex-001__1__2"}]}},{"id":"display-contents-flex-001__1__0-194","name":"display-contents-flex-001__1__0","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-display__display-contents-flex-001__1-193"},"meta":{"role":"ws-after"}},{"id":"display-contents-flex-001__1__0__0-195","name":"display-contents-flex-001__1__0__0","properties":[],"slot":{"parent":"display-contents-flex-001__1__0-194"},"text":"A"},{"id":"display-contents-flex-001__1__1-196","name":"display-contents-flex-001__1__1","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-display__display-contents-flex-001__1-193"},"meta":{"role":"ws-after"}},{"id":"display-contents-flex-001__1__1__0-197","name":"display-contents-flex-001__1__1__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"display-contents-flex-001__1__1-196"},"text":"S","meta":{"runs":[{"text":"S"},{"child":"display-contents-flex-001__1__1__0__0"}]}},{"id":"display-contents-flex-001__1__1__0__0-198","name":"display-contents-flex-001__1__1__0__0","properties":[],"slot":{"parent":"display-contents-flex-001__1__1__0-197"},"text":"0"},{"id":"display-contents-flex-001__1__2-199","name":"display-contents-flex-001__1__2","properties":[{"type":"Display","data":"CONTENTS"},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-display__display-contents-flex-001__1-193"},"text":"S"}]}"""
        const val ROWS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-tr-001__0-245","name":"wpt__css-display__display-contents-tr-001__0","properties":[],"text":"You should see the word PASS below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-tr-001__1-246","name":"wpt__css-display__display-contents-tr-001__1","properties":[{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},{"id":"display-contents-tr-001__1__0-247","name":"display-contents-tr-001__1__0","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"wpt__css-display__display-contents-tr-001__1-246"},"meta":{"sourceTag":"tr","role":"ws-after"}},{"id":"display-contents-tr-001__1__0__0-248","name":"display-contents-tr-001__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"display-contents-tr-001__1__0-247"},"text":"PA","meta":{"sourceTag":"td"}},{"id":"display-contents-tr-001__1__1-249","name":"display-contents-tr-001__1__1","properties":[{"type":"Display","data":"CONTENTS"}],"slot":{"parent":"wpt__css-display__display-contents-tr-001__1-246"},"meta":{"sourceTag":"tr"}},{"id":"display-contents-tr-001__1__1__0-250","name":"display-contents-tr-001__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"display-contents-tr-001__1__1-249"},"text":"SS","meta":{"sourceTag":"td"}}]}"""
    }

    /** Wave 58 (L47) — SEEN FAILING without the `variables` clause of `opened`. */
    @Test
    fun `an inline box with custom properties stays around its inline-blocks`() {
        fun d(value: String) = listOf(IRProperty("Display", JsonPrimitive(value)))
        val chips = listOf("a", "b").map { IRComponent(id = it, name = it, properties = d("INLINE_BLOCK")) }
        fun ids(variables: Map<String, String>?) = ComposedTreeRules.applied(IRComponent(id = "p", name = "p", children = listOf(
            IRComponent(id = "span", name = "span", properties = d("INLINE"), children = chips, variables = variables)))).children!!.map { it.id }
        assertEquals(listOf("span"), ids(mapOf("--accent" to "#c00")))
        assertEquals(listOf("a", "b"), ids(null))
    }
}
