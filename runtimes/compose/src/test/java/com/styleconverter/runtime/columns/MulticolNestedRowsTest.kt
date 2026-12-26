package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 58 lane L3 (U3) — a multicol container inside the column of another one
 * makes ROWS of columns where an outer edge cuts it ([MulticolNestedRows]). The
 * N and P rows of MulticolNestedRowsTests.swift, on the same two documents:
 * per-test IR of run wave57-final (anchor-position-multicol-nested-001 without
 * what the plan never reads, abspos-multicol-in-second-outer-clipped verbatim),
 * the test's name in ids and names shortened to "t".
 */
class MulticolNestedRowsTest {

    private typealias Cuts = MulticolNestedRows.Cuts

    private fun tree(json: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(json))

    /** The component whose id ends in [suffix]. */
    private fun find(list: List<IRComponent>, suffix: String): IRComponent? {
        for (c in list) {
            if (c.id.endsWith(suffix)) return c
            find(c.children.orEmpty(), suffix)?.let { return it }
        }
        return null
    }

    private fun box(json: String, suffix: String): IRComponent = find(tree(json), suffix)!!

    private fun px(type: String, value: Int) = IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(value))))

    /** Outer columns of 100px: a strip with 10px of padding, a wrapper, `before`, the inner container. */
    private fun strip(wrapper: List<IRProperty>, before: List<IRComponent> = emptyList()): IRComponent {
        val inner = IRComponent("v-in", "i", listOf(IRProperty("ColumnCount", JsonPrimitive(2)), px("Height", 200)))
        val wrap = IRComponent("v-wrap", "w", wrapper, children = before + inner)
        return IRComponent("v-strip", "s", listOf(px("Height", 390), px("PaddingTop", 10)), children = listOf(wrap))
    }

    private fun item(vararg kids: IRComponent, extra: List<IRProperty> = listOf(px("Height", 60))) =
        IRComponent("v-item", "b", extra, children = kids.toList())

    @Test
    fun `N1 an inner container down the strip gets the rest of its outer column`() {
        // 3px border + 3px padding + the 110px spacer = 116: 84px are left.
        val expected = mapOf("t__1__1__0__1-776" to Cuts(84.0, 100.0))
        assertEquals(expected, MulticolNestedRows.cuts(box(NESTED001, "-774"), 100.0))
        // The same from the outer container itself (its px height is the column height).
        assertEquals(expected, MulticolNestedRows.cutsOf(box(NESTED001, "-773")))
    }

    @Test
    fun `N2 an absolute container without top sits at its static place`() {
        assertEquals(mapOf("t__1__0__0-040" to Cuts(100.0, 100.0)),
            MulticolNestedRows.cuts(box(CLIPPED, "-039"), 100.0))
    }

    @Test
    fun `N3 a container that fits in its outer column is not cut`() {
        assertEquals(emptyMap<String, Cuts>(), MulticolNestedRows.cuts(box(NESTED001, "-774"), 400.0))
    }

    @Test
    fun `N4 the strip height of the cut container is its border box`() {
        // 290px of content, 3 + 4 of border and 3 + 4 of padding.
        val input = MulticolNestedRows.inputFor(box(NESTED001, "-776"), Cuts(84.0, 100.0))
        assertEquals(MulticolNestedRows.Input(Cuts(84.0, 100.0), 304.0), input)
        assertNull(MulticolNestedRows.inputFor(box(NESTED001, "-776"), null))
    }

    @Test
    fun `P rows - places that are not proven get no entry`() {
        val none = emptyMap<String, Cuts>()
        // P1, the control: 10px of padding, then the 60px box.
        assertEquals(mapOf("v-in" to Cuts(30.0, 100.0)), MulticolNestedRows.cuts(strip(emptyList(), listOf(item())), 100.0))
        // P2 and P5: a vertical margin, physical or logical; a logical padding or border.
        for (type in listOf("MarginTop", "MarginBlockStart", "MarginInlineStart", "PaddingBlockStart", "BorderBlockStartWidth")) {
            assertEquals(type, none, MulticolNestedRows.cuts(strip(listOf(px(type, 30))), 100.0))
        }
        // P3 and P4: the items of a flex row or a grid do not stack; a float leaves the flow.
        for (odd in listOf(IRProperty("Display", JsonPrimitive("FLEX")), IRProperty("Display", JsonPrimitive("GRID")),
            IRProperty("Float", JsonPrimitive("LEFT")))) {
            assertEquals(odd.type, none, MulticolNestedRows.cuts(strip(listOf(odd), listOf(item())), 100.0))
        }
    }

    @Test
    fun `P6 a first child margin leaves a declared-height box without a top band`() {
        // The kid's 20px margin collapses through the top of the 60px box and
        // moves it down (CSS 2.1 §8.3.1): nothing below it is proven.
        val kid = IRComponent("v-kid", "k", listOf(px("MarginTop", 20), px("Height", 10)))
        assertNull(MulticolNestedProof.flowHeightPx(item(kid)))
        assertEquals(emptyMap<String, Cuts>(), MulticolNestedRows.cuts(strip(emptyList(), listOf(item(kid))), 100.0))
        // With a top padding on the box the margin stays inside: proven.
        val padded = item(kid, extra = listOf(px("PaddingTop", 1), px("Height", 59)))
        assertEquals(60.0, MulticolNestedProof.flowHeightPx(padded)!!, 0.0)
        assertEquals(mapOf("v-in" to Cuts(30.0, 100.0)), MulticolNestedRows.cuts(strip(emptyList(), listOf(padded)), 100.0))
    }

    @Test
    fun `P7 a child that is not taller than a column is not fragmented - no cuts`() {
        fun outer(childHeight: Int, absolute: Boolean): IRComponent {
            val position = if (absolute) listOf(IRProperty("Position", JsonPrimitive("ABSOLUTE"))) else emptyList()
            val inner = IRComponent("v-in", "i",
                position + listOf(IRProperty("ColumnCount", JsonPrimitive(2)), px("Height", 200)))
            val relative = if (absolute) listOf(IRProperty("Position", JsonPrimitive("RELATIVE"))) else emptyList()
            val only = IRComponent("v-only", "o", relative + px("Height", childHeight), children = listOf(inner))
            return IRComponent("v-out", "c",
                listOf(IRProperty("ColumnCount", JsonPrimitive(4)), px("Height", 100)), children = listOf(only))
        }
        for (absolute in listOf(false, true)) {
            // 50px or exactly one column: the outer container has one piece, nothing is cut.
            assertEquals(emptyMap<String, Cuts>(), MulticolNestedRows.cutsOf(outer(50, absolute)))
            assertEquals(emptyMap<String, Cuts>(), MulticolNestedRows.cutsOf(outer(100, absolute)))
            // The same document with a child of 390px is cut at the first edge.
            assertEquals(mapOf("v-in" to Cuts(100.0, 100.0)), MulticolNestedRows.cutsOf(outer(390, absolute)))
            // The walk alone would record the short one: the gate is in cutsOf.
            assertEquals(1, MulticolNestedRows.cuts(outer(50, absolute).children!!.single(), 100.0).size)
        }
    }

    @Test
    fun `P8 a cut container whose strip fits its own height draws no rows and says so`() {
        val inner = IRComponent("v-in", "i", listOf(IRProperty("ColumnCount", JsonPrimitive(2)), px("Height", 200)))
        // Fits (200 of 200), overflows (201), strip height not proven.
        assertEquals(false, MulticolNestedRows.drawsRows(inner, 200.0))
        assertEquals(true, MulticolNestedRows.drawsRows(inner, 201.0))
        assertEquals(false, MulticolNestedRows.drawsRows(inner, null))
        // nested-001: 304px in a container of 200px.
        assertEquals(true, MulticolNestedRows.drawsRows(box(NESTED001, "-776"), 304.0))
    }

    @Test
    fun `N5 to N7 rows follow the outer edges`() {
        // nested-001: 304px of content in 2 columns, rows of 84 and 100.
        val rows = MulticolNestedRows.rows(Cuts(84.0, 100.0), 200.0, 304.0, 2)
        assertEquals(listOf(84.0, 100.0), rows.map { it.heightPx })
        assertEquals(listOf(0.0, 84.0), rows.map { it.topPx })
        assertEquals(listOf(listOf(0.0, 84.0), listOf(168.0, 268.0)), rows.map { r -> r.windows.map { it.consumedPx } })
        // clipped: 300px of content, two rows of 100; the fourth column is empty.
        val clipped = MulticolNestedRows.rows(Cuts(100.0, 100.0), 200.0, 300.0, 2)
        assertEquals(listOf(2, 1), clipped.map { it.windows.size })
        assertEquals(200.0, clipped.last().windows.first().consumedPx, 0.0)
        // 500px in a 150px box cut after 100: what is left overflows in the last row.
        val over = MulticolNestedRows.rows(Cuts(100.0, 100.0), 150.0, 500.0, 2)
        assertEquals(listOf(100.0, 50.0), over.map { it.heightPx })
        assertEquals(6, over.last().windows.size)
    }

    @Test
    fun `the rows become draw fragments in device px`() {
        // nested-001 at 2 device px per CSS px: columns of 120 with a gap of 20.
        val fragments = MulticolNestedRows.fragments(
            MulticolNestedRows.Input(Cuts(84.0, 100.0), 304.0), scale = 2f, innerHeightDevicePx = 400,
            columnWidthPx = 120, columnGapPx = 20, columnCount = 2)!!
        // Per fragment: left, top, height, shift of the strip.
        assertEquals(listOf(listOf(0, 0, 168, 0), listOf(140, 0, 168, -168), listOf(0, 168, 200, -168),
            listOf(140, 168, 200, -368)),
            fragments.map { listOf(it.clipLeft, it.clipTop, it.clipHeight, it.translateY) })
        assertEquals(listOf(120, 120, 120, 120), fragments.map { it.clipWidth })
        assertEquals(fragments.map { it.clipLeft }, fragments.map { it.translateX })
    }

    private companion object {
        const val NESTED001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-771","name":"t__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":110}},{"type":"Display","data":"BLOCK"}]},{"id":"t__1__0-772","name":"t__1__0","properties":[{"type":"Height","data":{"type":"length","px":10}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":358}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1-771"}},{"id":"t__1__1-773","name":"t__1__1","properties":[{"type":"ColumnCount","data":4},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":630}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1-771"}},{"id":"t__1__1__0-774","name":"t__1__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":144}},{"type":"Height","data":{"type":"length","px":310}},{"type":"PaddingTop","data":{"px":3}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":4}},{"type":"PaddingLeft","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":4}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1-773"}},{"id":"t__1__1__0__0-775","name":"t__1__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":110}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":144}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0-774"}},{"id":"t__1__1__0__1-776","name":"t__1__1__0__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":200}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0-774"}},{"id":"t__1__1__0__1__0-777","name":"t__1__1__0__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":54}},{"type":"Height","data":{"type":"length","px":290}},{"type":"PaddingTop","data":{"px":3}},{"type":"PaddingRight","data":{"px":2}},{"type":"PaddingBottom","data":{"px":4}},{"type":"PaddingLeft","data":{"px":1}},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":4}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1-776"}},{"id":"t__1__1__0__1__0__0-778","name":"t__1__1__0__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":60}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":54}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__1__0__1-779","name":"t__1__1__0__1__0__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"MarginLeft","data":{"px":10}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":150}},{"type":"Position","data":"STATIC"},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__1__0__2-780","name":"t__1__1__0__1__0__2","properties":[{"type":"Height","data":{"type":"length","px":80}},{"type":"Position","data":"STATIC"},{"type":"Width","data":{"type":"length","px":54}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__1__0__3-781","name":"t__1__1__0__1__0__3","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":11}},{"type":"Top","data":{"px":66}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":150}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0__1__0-777"}},{"id":"t__1__1__0__2-790","name":"t__1__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":13}},{"type":"Top","data":{"px":116}},{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":132}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1__1__0-774"}},{"id":"t__1__2-795","name":"t__1__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":174}},{"type":"Top","data":{"px":10}},{"type":"Width","data":{"type":"length","px":180}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"t__1-771"}}]}"""
        const val CLIPPED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1-038","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"ColumnFill","data":"AUTO"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"t__1__0-039","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"OverflowY","data":"CLIP"},{"type":"Height","data":{"type":"length","px":200}}],"slot":{"parent":"t__1-038"}},{"id":"t__1__0__0-040","name":"t__1__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":200}},{"type":"ColumnFill","data":"AUTO"}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__0__0-041","name":"t__1__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":300}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0__0-040"}},{"id":"t__1__0__1-042","name":"t__1__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__2-043","name":"t__1__0__2","properties":[{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"t__1__0-039"},"meta":{"role":"ws-after"}},{"id":"t__1__0__3-044","name":"t__1__0__3","properties":[{"type":"MarginLeft","data":"auto"},{"type":"Width","data":{"type":"percentage","value":50}},{"type":"Height","data":{"type":"length","px":1000}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"t__1__0-039"}}]}"""
    }
}
