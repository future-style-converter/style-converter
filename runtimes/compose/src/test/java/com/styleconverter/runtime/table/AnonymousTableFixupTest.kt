package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 56 lane L14 (U3) — pins for [AnonymousTableFixup] on the wave56-open
 * per-test IR of the four css-tables fixup pages (the <p> and the inert
 * properties left out). The Swift twin is AnonymousTableFixupTests.
 */
class AnonymousTableFixupTest {

    /** Decode + slot-compose exactly as the harness does; the parent of the parts is the only root. */
    private fun root(componentsJson: String): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).single()

    /** fixup-dynamic-anonymous-inline-table-001 — two row groups, one loose cell in each. */
    private val inline001 = """
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1-229","name":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1","properties":[{"type":"Position","data":"STATIC"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"}],"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__0-230","name":"fixup-dynamic-anonymous-inline-table-001__1__0","properties":[{"type":"Display","data":"TABLE_ROW_GROUP"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1-229"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__0__0-231","name":"fixup-dynamic-anonymous-inline-table-001__1__0__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__0-230"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__0__0__0-232","name":"fixup-dynamic-anonymous-inline-table-001__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__0__0-231"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__1-233","name":"fixup-dynamic-anonymous-inline-table-001__1__1","properties":[{"type":"Display","data":"TABLE_ROW_GROUP"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-001__1-229"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__1__0-234","name":"fixup-dynamic-anonymous-inline-table-001__1__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__1-233"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-001__1__1__0__0-235","name":"fixup-dynamic-anonymous-inline-table-001__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-001__1__1__0-234"}}
    """.trimIndent()

    /** fixup-dynamic-anonymous-inline-table-002 — a loose cell, then a row. */
    private val inline002 = """
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1-237","name":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1","properties":[{"type":"Position","data":"STATIC"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"}],"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__0-238","name":"fixup-dynamic-anonymous-inline-table-002__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1-237"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__0__0-239","name":"fixup-dynamic-anonymous-inline-table-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-002__1__0-238"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__1-240","name":"fixup-dynamic-anonymous-inline-table-002__1__1","properties":[{"type":"Display","data":"TABLE_ROW"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-002__1-237"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__1__0-241","name":"fixup-dynamic-anonymous-inline-table-002__1__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-002__1__1-240"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-002__1__1__0__0-242","name":"fixup-dynamic-anonymous-inline-table-002__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-002__1__1__0-241"}}
    """.trimIndent()

    /** fixup-dynamic-anonymous-inline-table-003 — two loose cells in a <span> in a <div>. */
    private val inline003 = """
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-003__1-244","name":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-003__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"STATIC"},{"type":"Height","data":{"type":"length","px":104}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}]},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0-245","name":"fixup-dynamic-anonymous-inline-table-003__1__0","properties":[{"type":"Position","data":"STATIC"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-inline-table-003__1-244"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__0-246","name":"fixup-dynamic-anonymous-inline-table-003__1__0__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0-245"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__0__0-247","name":"fixup-dynamic-anonymous-inline-table-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0__0-246"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__1-248","name":"fixup-dynamic-anonymous-inline-table-003__1__0__1","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0-245"},"meta":{"sourceTag":"span"}},
        {"id":"fixup-dynamic-anonymous-inline-table-003__1__0__1__0-249","name":"fixup-dynamic-anonymous-inline-table-003__1__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"fixup-dynamic-anonymous-inline-table-003__1__0__1-248"}}
    """.trimIndent()

    /** fixup-dynamic-anonymous-table-001 — two loose cells in a <div>. */
    private val table001 = """
        {"id":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1-251","name":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1","properties":[{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}]},
        {"id":"fixup-dynamic-anonymous-table-001__1__0-252","name":"fixup-dynamic-anonymous-table-001__1__0","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1-251"},"meta":{"sourceTag":"span","role":"ws-after"}},
        {"id":"fixup-dynamic-anonymous-table-001__1__1-253","name":"fixup-dynamic-anonymous-table-001__1__1","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Position","data":"STATIC"}],"slot":{"parent":"wpt__css-tables__fixup-dynamic-anonymous-table-001__1-251"},"meta":{"sourceTag":"span"}}
    """.trimIndent()

    /** height-distribution/percentage-sizing-of-table-cell-007 — `<table><td>`, verbatim. */
    private val directCell = """
        {"id":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0-275","name":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0","properties":[{"type":"Height","data":{"type":"percentage","value":100}}],"meta":{"sourceTag":"table"}},
        {"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0-276","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0","properties":[{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingRight","data":{"px":1}},{"type":"PaddingBottom","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}}],"slot":{"parent":"wpt__css-tables__height-distribution__percentage-sizing-of-table-cell-007__0-275"},"meta":{"sourceTag":"td"}},
        {"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0-277","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"OverflowY","data":"SCROLL"}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-007__0__0-276"}},
        {"id":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0__0-278","name":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"height-distribution__percentage-sizing-of-table-cell-007__0__0__0-277"}}
    """.trimIndent()

    /** The tree as nested display names, the anonymous boxes marked with a star. */
    private fun shape(c: IRComponent): String {
        val display = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Display" }?.data)
        val star = if (TableBodyForest.isAnonymous(c)) "*" else ""
        val kids = c.children.orEmpty().joinToString(",") { shape(it) }
        return "$star$display" + if (kids.isEmpty()) "" else "($kids)"
    }

    @Test
    fun `inline-table-001 - the groups are stacked in one table and their cells get rows`() {
        val cell = "TABLE_CELL(BLOCK)"
        assertEquals(
            "INLINE(*TABLE(TABLE_ROW_GROUP(*TABLE_ROW($cell)),TABLE_ROW_GROUP(*TABLE_ROW($cell))))",
            shape(AnonymousTableFixup.resolve(root(inline001))))
    }

    @Test
    fun `inline-table-002 - the loose cell gets its own row above the declared one`() {
        assertEquals(
            "INLINE(*TABLE(*TABLE_ROW(TABLE_CELL(BLOCK)),TABLE_ROW(TABLE_CELL(BLOCK))))",
            shape(AnonymousTableFixup.resolve(root(inline002))))
    }

    @Test
    fun `inline-table-003 and table-001 - two loose cells share one row`() {
        val span = root(inline003).children!!.single()
        assertEquals("INLINE(*TABLE(*TABLE_ROW(TABLE_CELL(BLOCK),TABLE_CELL(BLOCK))))",
            shape(AnonymousTableFixup.resolve(span)))
        val fixed = AnonymousTableFixup.resolve(root(table001))
        assertEquals("BLOCK(*TABLE(*TABLE_ROW(TABLE_CELL,TABLE_CELL)))", shape(fixed))
        // The renderer's table path consumes the result, without demo ink and with content-wide columns.
        val table = fixed.children!!.single()
        assertEquals(2, TableBoxTree.rowsOf(table.children, true).single().children!!.size)
        assertEquals(TableCellHug.Chrome(stroke = false, hug = true), TableCellHug.chrome(table, true))
    }

    @Test
    fun `cell-007 - a td directly in a table gets the row that makes the table a grid`() {
        val table = root(directCell)
        assertEquals(false, TableBoxTree.consumableRowList(table.children, true))   // why the 2 px were lost
        val fixed = AnonymousTableFixup.resolve(table)
        assertEquals(true, TableBoxTree.consumableRowList(fixed.children, true))
        assertEquals(listOf("td"), fixed.children!!.single().children!!.map { it._tag })
        // Without spacing (css-tables/absolute-tables-013 …) the table stays as it was.
        val zero = table.copy(properties = table.properties +
            IRProperty("BorderSpacing", kotlinx.serialization.json.Json.parseToJsonElement("""{"type":"single","px":0}""")))
        assertSame(zero, AnonymousTableFixup.resolve(zero))
        val collapsed = table.copy(properties = table.properties + IRProperty("BorderCollapse", JsonPrimitive("COLLAPSE")))
        assertSame(collapsed, AnonymousTableFixup.resolve(collapsed))
    }

    /** Wave 61: `display: table` around one `table-cell` with a text: without a row the cell was one, and drew nothing. */
    @Test
    fun `a cell with nothing but text gets its row without spacing too`() {
        fun prop(display: String) = listOf(com.styleconverter.runtime.core.ir.IRProperty("Display", kotlinx.serialization.json.JsonPrimitive(display)))
        val cell = IRComponent(id = "c", name = "c", properties = prop("TABLE_CELL"), _text = "Mid")
        val table = IRComponent(id = "t", name = "t", properties = prop("TABLE"), children = listOf(cell))
        val row = AnonymousTableFixup.resolve(table).children!!.single()
        assertEquals(TableBoxTree.Role.ROW, TableBoxTree.roleOf(row))
        assertSame(cell, row.children!!.single())
        // A cell with boxes keeps the block path.
        val boxes = table.copy(children = listOf(cell.copy(_text = null, children = listOf(IRComponent(id = "d", name = "d")))))
        assertSame(boxes, AnonymousTableFixup.resolve(boxes))
    }

    @Test
    fun `everything else comes back as the same instance`() {
        val div = root(table001)
        fun with(display: String) = div.copy(properties =
            div.properties.map { if (it.type == "Display") IRProperty("Display", JsonPrimitive(display)) else it })
        // Real table parents, item containers and boxless parents are not touched.
        for (d in listOf("TABLE", "TABLE_ROW", "TABLE_ROW_GROUP", "TABLE_CELL", "FLEX", "GRID", "CONTENTS")) {
            val parent = with(d)
            assertSame(d, parent, AnonymousTableFixup.resolve(parent))
        }
        val block = root(inline003)                                     // its only child is a plain <span>
        assertSame(block, AnonymousTableFixup.resolve(block))
        val text = div.copy(_text = "text beside the cells")
        assertSame(text, AnonymousTableFixup.resolve(text))
    }

    /** The seam is a @Composable: a source pin, this module's idiom (TableCellHugSeamWiringTest). */
    @Test
    fun `RenderComponent applies the fixup under capture mode`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val text = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        val seam = text.substringAfter("if (!tableRulesActive) folded").take(300)
        assertTrue(seam.contains("AnonymousTableFixup.resolve("))
    }
}
