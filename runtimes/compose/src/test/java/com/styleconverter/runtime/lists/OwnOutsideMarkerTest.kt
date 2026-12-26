package com.styleconverter.runtime.lists

// Wave 58 (L9 U5) — which boxes hang a marker of their own, and where. Boxes as in
// the per-test IR of the named documents. Twin: OwnOutsideMarkerTests.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.lists.OwnOutsideMarker.Insets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class OwnOutsideMarkerTest {

    private fun box(props: String, rest: String = ""): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"a","name":"a","properties":[$props]$rest}]}"""))[0]

    private fun insets(props: String, rest: String = "") =
        box(props, rest).let { OwnOutsideMarker.insetsFor(it, it.properties, rtl = false) }

    private val item = """{"type":"Display","data":"LIST_ITEM"}"""
    private fun p(type: String, px: Int) = """{"type":"$type","data":{"px":$px}}"""

    @Test
    fun `an outside item by its own display hangs from its border edge`() {
        // css-lists/change-list-style-position-002, the outer box.
        assertEquals(Insets(40f, 5f), insets("$item,${p("MarginLeft", 40)},${p("BorderTopWidth", 5)}"))
        // css-display/display-flow-root-list-item-001, the first and the last box.
        val flowRoot = item.replace("LIST_ITEM", "FLOW_ROOT_LIST_ITEM")
        assertEquals(Insets(0f, 20f), insets("$flowRoot,${p("MarginTop", 20)}", ""","meta":{"sourceTag":"span"}"""))
        assertEquals(Insets(0f, 3f), insets("$flowRoot,${p("BorderTopWidth", 3)}"))
        // css-anchor-position/anchor-position-multicol-011: the "y" is in column two.
        assertEquals(Insets(40f, 0f, onText = false),
            insets("""$item,${p("MarginLeft", 40)},{"type":"ColumnCount","data":{"type":"count","value":2}}"""))
    }

    @Test
    fun `every box without a marker of this kind is left alone`() {
        assertNull("not a list item", insets("""{"type":"Display","data":"BLOCK"}"""))
        // An <li> in a list is marked by its list.
        assertNull("an li", insets(item, ""","meta":{"sourceTag":"li"}"""))
        // css-lists/change-list-style-position-003: `inside` is a line of its own.
        assertNull("inside", insets("""$item,{"type":"ListStylePosition","data":"INSIDE"}"""))
        assertNull("no type", insets("""$item,{"type":"ListStyleType","data":"none"}"""))
        // css-lists/counter-reset-reversed-list-item.
        assertNull("no marker box", insets(item, ""","pseudos":{"marker":{"properties":{"content":"none"}}}"""))
        // css-pseudo/first-letter-list-item-dynamic-001: its own clip hides it.
        assertNull("clipped", insets("""$item,{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"}"""))
        // css-cascade/all-prop-001: `all` takes the display back.
        assertNull("reset", insets("""$item,{"type":"All","data":"INITIAL"}"""))
        assertNull("auto margin", insets("""$item,{"type":"MarginLeft","data":"auto"}"""))
        assertNull("out of flow", insets("""$item,{"type":"Position","data":"ABSOLUTE"}"""))
    }

    @Test
    fun `flow-root list-item is a list item for an li too`() {
        val own = box("""{"type":"Display","data":"FLOW_ROOT_LIST_ITEM"}""").properties.map { it.type to it.data }
        assertFalse(ListItemMarkerGate.displayTakesMarkerAway(own))
    }

    @Test
    fun `the hang moves in by the margin and down to the content`() {
        fun place(baselines: Boolean, rtl: Boolean = false) = ListMarkerOutsideHang.place(
            markerWidth = 17, markerHeight = 20, markerBaseline = 15,
            itemWidth = 100, itemHeight = 50, itemBaseline = 30,
            gapPx = 0, alignsByBaseline = baselines, rtl = rtl, insetStartPx = 40, insetTopPx = 5)
        assertEquals(ListMarkerOutsideHang.Placement(23, 15, 100, 50), place(true))
        assertEquals(ListMarkerOutsideHang.Placement(23, 5, 100, 50), place(false))
        assertEquals(60, place(true, rtl = true).markerX)
    }

    /** Wave 58 (L47) — SEEN FAILING without the log lines. */
    @Test
    fun `a marker that is not drawn says why`() {
        fun reasonFor(props: String, rest: String = ""): String? {
            PropertyTracker.reset()
            assertNull(insets(props, rest))
            return PropertyTracker.getReport().unhandled.singleOrNull { it.startsWith("OwnOutsideMarker::") }?.substringAfter("::")
        }
        // An `em` is read as 16 px here (ValueExtractors.extractDp); the twin refuses it.
        assertEquals("MarginLeft", reasonFor("""$item,{"type":"MarginLeft","data":"auto"}"""))
        assertEquals("PaddingTop", reasonFor("""$item,{"type":"PaddingTop","data":{"original":{"v":1,"u":"CH"}}}"""))
        assertEquals("all", reasonFor("""{"type":"All","data":"INITIAL"},$item"""))
        assertEquals("out-of-flow", reasonFor("""$item,{"type":"Position","data":"ABSOLUTE"}"""))
        assertEquals("content", reasonFor(item, ""","pseudos":{"marker":{"properties":{"content":"\"x\""}}}"""))
        // Here CSS has no marker either.
        assertNull(reasonFor(item, ""","pseudos":{"marker":{"properties":{"content":"none"}}}"""))
        assertNull(reasonFor("""$item,{"type":"OverflowX","data":"HIDDEN"}"""))
    }
}
