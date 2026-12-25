package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.ir.IRProperty
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 — a negative top margin shortens the table cell it stands in
 * ([NegativeTopInCell]). The cells of CSS2/css21-errata/s-11-1-1b-002 and -007
 * from the wave57-probe per-test IR, verbatim but for the cell's slot. The Swift
 * twin draws the first page: TableCaptionWrapperRasterTests.
 */
class NegativeTopInCellTest {

    /** Decode + slot-compose as the harness does; the first root. */
    private fun root(componentsJson: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).first()

    private fun pull(cell: IRComponent) = NegativeTopInCell.shortenPx(cell, cell.children!!.first())

    /** [cell] with [change] applied to its child's properties. */
    private fun child(cell: IRComponent, change: (List<IRProperty>) -> List<IRProperty>) =
        cell.copy(children = cell.children!!.map { it.copy(properties = change(it.properties)) })

    @Test
    fun `the cell of s-11-1-1b-002 is 20 px high, so the table's clip takes the red strip`() {
        val cell = root(CELL_002)
        assertEquals(-15f, pull(cell)!!, 0f)
        // 25 px of black and 10 px of red border, less 15: what Chrome reports for the td.
        assertEquals(20, NegativeTopInCell.reportedHeight(35, -15, 0))
        // -007: 35 px pulled up by 25.
        assertEquals(-25f, pull(root(CELL_007))!!, 0f)
        assertEquals(10, NegativeTopInCell.reportedHeight(35, -25, 0))
    }

    @Test
    fun `a box pulled up by more than its height leaves none`() {
        assertEquals(0, NegativeTopInCell.reportedHeight(10, -15, 0))
        // A minimum the row insists on wins.
        assertEquals(12, NegativeTopInCell.reportedHeight(20, -15, 12))
    }

    @Test
    fun `everything but the only in-flow box of a cell is left alone`() {
        val cell = root(CELL_002)
        // Not a cell: elsewhere the margin can leave the parent (CSS 2.1 §8.3.1).
        assertNull(pull(cell.copy(_tag = null)))
        // Company, or the cell's own text.
        assertNull(pull(cell.copy(children = cell.children!! + cell.children!!)))
        assertNull(pull(cell.copy(_text = "x")))
        // Out of flow, floated, a second negative margin, a positive one, an em one.
        fun plus(type: String, value: kotlinx.serialization.json.JsonElement) =
            child(cell) { list -> list.filter { it.type != type } + IRProperty(type, value) }
        assertNull(pull(plus("Position", JsonPrimitive("ABSOLUTE"))))
        assertNull(pull(plus("Float", JsonPrimitive("LEFT"))))
        assertNull(pull(plus("MarginBottom", buildJsonObject { put("px", -5) })))
        assertNull(pull(plus("MarginTop", buildJsonObject { put("px", 5) })))
        assertNull(pull(plus("MarginTop", buildJsonObject {
            put("original", buildJsonObject { put("v", -1); put("u", "EM") }) })))
        // In a vertical mode the top margin is an inline margin.
        assertNull(pull(cell.copy(properties = cell.properties + IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL")))))
    }

    @Test
    fun `the block loop mounts it on the child, in WPT capture`() {
        val mount = renderer.indexOf(
            ".then(if (LocalWptCaptureMode.current)\n" +
                "                                    com.styleconverter.runtime.table.NegativeTopInCell.mount(component, child)")
        // The slot in front of it is one closed expression: `a ?: b.then(mount)`
        // would lose the mount whenever `a` is there.
        val slot = renderer.indexOf("((if (LocalWptCaptureMode.current)\n" +
            "                                com.styleconverter.runtime.layout.position.VerticalBlockStartChild.slotFor(")
        val closed = renderer.indexOf("parentRtl = LocalLayoutDirection.current == LayoutDirection.Rtl,\n" +
            "                                ))\n", slot)
        assertTrue(slot in 1 until closed && closed < mount)
    }

    /** The renderer's text: a composable cannot run in this module's JVM tests. */
    private val renderer: String by lazy {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        val CELL_002 = """
            {"id":"css21-errata__s-11-1-1b-002__1__1__0-138","name":"css21-errata__s-11-1-1b-002__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"meta":{"sourceTag":"td"}},
            {"id":"css21-errata__s-11-1-1b-002__1__1__0__0-139","name":"css21-errata__s-11-1-1b-002__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":25}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-15}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-002__1__1__0-138"}}
        """.trimIndent()
        val CELL_007 = """
            {"id":"css21-errata__s-11-1-1b-007__1__0__0-159","name":"css21-errata__s-11-1-1b-007__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"meta":{"sourceTag":"td"}},
            {"id":"css21-errata__s-11-1-1b-007__1__0__0__0-160","name":"css21-errata__s-11-1-1b-007__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":25}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-25}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-007__1__0__0-159"}}
        """.trimIndent()
    }
}
