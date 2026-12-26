package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 58 (lane L1): a nested box keeps its browser margin and its static x when it is lifted. Twin: SwiftUI LiftedBoxStartTests.swift. */
class LiftedBoxStartTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private val cellBody = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css2__css21-errata__s-11-1-1b-005__0-006","name":"wpt__CSS2__css21-errata__s-11-1-1b-005__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Display","data":"TABLE"},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"MarginTop","data":{"px":40}},{"type":"MarginRight","data":{"px":8}},{"type":"MarginBottom","data":{"px":8}},{"type":"MarginLeft","data":{"px":8}}],"meta":{"role":"body-root"}},
        {"id":"wpt__css2__css21-errata__s-11-1-1b-005__1-007","name":"wpt__CSS2__css21-errata__s-11-1-1b-005__1","properties":[{"type":"Display","data":"TABLE_CELL"},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}]},
        {"id":"css21-errata__s-11-1-1b-005__0-008","name":"css21-errata__s-11-1-1b-005__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}}],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-005__1-007"},"text":"Test passes if there is a black square below.","meta":{"sourceTag":"p"}}
        ]}
    """.trimIndent()

    private fun lifted(doc: String) = CanvasRootHoist.collectCanvasHoisted(PagePlacement.rewrite(roots(doc))).single()

    private fun px(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()

    @Test
    fun `the paragraph starts at the cell's content edge and one em lower`() {
        val p = lifted(cellBody)
        assertEquals("""{"px":16.0}""", px(p, "MarginTop"))
        // The table's margin; the cell has none (CSS 2.1 §8.3).
        assertEquals("""{"px":8.0}""", px(p, "Left"))
    }

    @Test
    fun `declared values win`() {
        val p = lifted(cellBody.replace("""{"type":"Position","data":"ABSOLUTE"}""",
            """{"type":"Position","data":"ABSOLUTE"},{"type":"MarginTop","data":{"px":3}},{"type":"Right","data":{"px":5}}"""))
        assertEquals("""{"px":3}""", px(p, "MarginTop"))
        assertEquals(null, px(p, "Left"))
    }

    @Test
    fun `an ancestor whose content edge is not known leaves the box at the page's edge`() {
        assertEquals(null, px(lifted(cellBody.replace("\"TABLE\"", "\"FLEX\"")), "Left"))
    }
}
