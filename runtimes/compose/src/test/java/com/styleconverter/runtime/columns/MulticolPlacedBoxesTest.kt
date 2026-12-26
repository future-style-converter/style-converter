package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 59 lane L1 (U3) — absolute boxes that are cut with their containing
 * block at the column edges ([MulticolPlacedBoxes]). The rows of
 * MulticolPlacedBoxesTests.swift, on the same documents: css-anchor-position
 * pages as the wave 59 page reader writes them, without the prose line and the
 * declarations at their initial values; the test's name in ids and names is
 * shortened to "t".
 */
class MulticolPlacedBoxesTest {

    private fun find(list: List<IRComponent>, id: String): IRComponent? {
        for (c in list) {
            if (c.id == id) return c
            find(c.children.orEmpty(), id)?.let { return it }
        }
        return null
    }

    /** [inherited] reaches the container, as the renderer writes it into its list. */
    private fun plan(
        json: String, id: String = "t__1", inherited: List<IRProperty> = emptyList(), log: (String) -> Unit = {}
    ): MulticolPlacedBoxes.Plan? {
        val box = find(SlotComposer.compose(IRDocumentDecoder.decode(json)), id)!!
        val whole = box.copy(properties = box.properties + inherited)
        return MulticolPlacedBoxes.plan(whole, inherited.map { it.type }.toSet(), log)
    }

    /** The pieces of one box as "x,y wxh from shiftX,shiftY". */
    private fun pieces(plan: MulticolPlacedBoxes.Plan?, id: String): List<String> =
        plan!!.pieces.filter { it.component.id == id }.map { p ->
            "${p.x.toInt()},${p.y.toInt()} ${p.width.toInt()}x${p.height.toInt()} from ${p.shiftX.toInt()},${p.shiftY.toInt()}"
        }

    /** The pixels of the container that no piece covers; [over] (x, y, width, height) counts as covered. */
    private fun bare(plan: MulticolPlacedBoxes.Plan?, over: List<Double> = listOf(0.0, 0.0, 0.0, 0.0)): Int {
        val rects = plan!!.pieces.map { listOf(it.x, it.y, it.width, it.height) } + listOf(over)
        return (0 until plan.width.toInt()).sumOf { x ->
            (0 until plan.height.toInt()).count { y ->
                rects.none { (l, t, w, h) -> x + 0.5 > l && x + 0.5 < l + w && y + 0.5 > t && y + 0.5 < t + h }
            }
        }
    }

    // The pieces (P rows)

    @Test
    fun `P1 an absolute box is cut where its containing block is cut`() {
        val plan = plan(M012)
        // 200px high in columns of 100px: the second half is in the second column.
        assertEquals(listOf("0,0 50x100 from 0,0", "50,0 50x100 from 0,-100"), pieces(plan, "t__1__0__1"))
        assertEquals(0, bare(plan))
    }

    @Test
    fun `P2 vertical columns are cut on the x axis`() {
        val plan = plan(M013)
        // 220px down the strip, 110px long, columns of 100px from right to left.
        assertEquals(listOf("0,50 80x10 from -30,0", "70,70 30x10 from 0,0"), pieces(plan, "t__1__1__3"))
        assertEquals(0, bare(plan))
    }

    @Test
    fun `P3 a spanner splits the strip and the writing mode is inherited`() {
        val plan = plan(COLSPAN003, "t__1__0", listOf(IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL"))))
        // The page's last box covers 80x60 of the container and hangs on the wrapper.
        assertEquals(0, bare(plan, over = listOf(0.0, 20.0, 80.0, 60.0)))
        assertEquals(listOf("60,0 20x100 from 0,0"), pieces(plan, "t__1__0__2"))
    }

    @Test
    fun `P4 an absolute grid item hangs on its area and is cut with it`() {
        val plan = plan(GRID001)
        // The area is 60px..160px of the strip; the columns are 100px.
        assertEquals(listOf("100,60 8x40 from 0,0", "310,0 8x60 from 0,-40"), pieces(plan, "t__1__1__4"))
        assertEquals(listOf("100,60 100x5 from 0,0"), pieces(plan, "t__1__1__6"))
        assertEquals(listOf("310,53 100x7 from 0,0"), pieces(plan, "t__1__1__7"))
    }

    @Test
    fun `P5 an absolute vertical block is one column that starts at the right`() {
        assertEquals(listOf("50,0 30x100 from 0,0"), pieces(plan(LIFTED008, "t__1__0__2"), "t__1__0__2__0"))
        // In flow the runtime has its own rules for such a box.
        assertNull(plan(LIFTED008.replace("ABSOLUTE", "RELATIVE"), "t__1__0__2"))
    }

    // What keeps the old path (N rows)

    private fun refusal(json: String): String? {
        var reason: String? = null
        assertNull(plan(json) { reason = it })
        return reason
    }

    @Test
    fun `N1 a container without absolute boxes in its columns is not read`() {
        // The boxes of 012 away from the container's child: nothing absolute is left in the columns.
        assertNull(refusal(M012.replace("\"parent\":\"t__1__0", "\"parent\":\"t__9")))
    }

    @Test
    fun `N2 an unknown property refuses and says so`() {
        assertEquals("t__1__0__1: Opacity", refusal(M012.replace("\"MarginTop\"", "\"Opacity\"")))
    }

    @Test
    fun `N3 a column edge in a padding refuses`() {
        // Two boxes with the padding: 50px end at the edge, 90px reach over it.
        val relative = """{"type":"Position","data":"RELATIVE"}"""
        fun padded(px: Int) = M012.replace(relative, relative + """,{"type":"PaddingTop","data":{"px":$px}}""")
        assertEquals(2, plan(padded(50))!!.pieces.size)
        assertEquals("a column edge in a border or padding", refusal(padded(90)))
    }

    @Test
    fun `N4 an absolute box that reaches past the spanner refuses`() {
        // 40px of colspan-003, moved from 30px..70px to 90px..130px of the strip; the spanner stands at 100px.
        val vertical = listOf(IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL")))
        for ((px, expected) in listOf(-30 to null, -60 to "t__1__0__0__1: past a spanner")) {
            val moved = COLSPAN003.replace("""{"type":"Left","data":{"px":0}}""", """{"type":"Left","data":{"px":$px}}""")
            var reason: String? = null
            val plan = plan(moved, "t__1__0", vertical) { reason = it }
            assertEquals(expected, reason)
            assertEquals(expected != null, plan == null)
        }
        // 017 with a second spanner behind everything: the box is written between the two.
        val second = """,{"id":"s","name":"s","properties":[{"type":"ColumnSpan","data":"ALL"},""" +
            """{"type":"Width","data":{"type":"length","px":5}},{"type":"Height","data":{"type":"length","px":100}}],""" +
            """"slot":{"parent":"t__1"}}]}"""
        assertEquals("t__1__0__5: past a spanner", refusal(M017.substringBeforeLast("]}") + second))
    }

    @Test
    fun `P7 a box after a spanner in its containing block is cut in the columns there`() {
        val plan = plan(M017)
        // 90px of the strip behind a spanner at 50px, columns of 80px from right to left.
        assertEquals(listOf("0,50 60x10 from -30,0", "50,70 30x10 from 0,0"), pieces(plan, "t__1__0__5"))
        assertEquals(0, bare(plan))
    }

    @Test
    fun `P6 a box without columns never cuts its content`() {
        // The 30px box of 008 with a child of 130px: it sticks out of its 80px parent in one piece.
        val child = """,{"id":"long","name":"long","properties":[{"type":"Width","data":{"type":"length","px":130}},""" +
            """{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1}}}],"slot":{"parent":"t__1__0__2__0"}}]}"""
        val long = LIFTED008.substringBeforeLast("]}") + child
        assertEquals(listOf("-50,0 130x100 from 0,0"), pieces(plan(long, "t__1__0__2"), "long"))
        val leftToRight = long.replace("VERTICAL_RL", "VERTICAL_LR")
        assertEquals(listOf("0,0 130x100 from 0,0"), pieces(plan(leftToRight, "t__1__0__2"), "long"))
    }

    private companion object {
        /** css-anchor-position/anchor-position-multicol-012 */
        const val M012 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__0__0","name":"t__1__0__0__0","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"MarginLeft","data":{"px":10}},{"type":"Height","data":{"type":"length","px":20}},{"type":"Width","data":{"type":"length","px":40}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__0__1","name":"t__1__0__0__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":30}},{"type":"Height","data":{"type":"length","px":170}},{"type":"Width","data":{"type":"length","px":50}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__1","name":"t__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":30}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":200}},{"type":"MarginTop","data":{"px":-30}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}}]}"""

        /** css-anchor-position/anchor-position-multicol-013 */
        const val M013 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ColumnCount","data":5},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"BlockSize","data":{"px":110}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":390}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1"}},{"id":"t__1__1__0","name":"t__1__1__0","properties":[{"type":"BlockSize","data":{"px":110}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__1","name":"t__1__1__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a"}},{"type":"InlineSize","data":{"px":10}},{"type":"BlockSize","data":{"px":110}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__2","name":"t__1__1__2","properties":[{"type":"BlockSize","data":{"px":170}},{"type":"Width","data":{"type":"length","px":170}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__3","name":"t__1__1__3","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":10}},{"type":"Left","data":{"px":170}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}}]}"""

        /** css-anchor-position/anchor-position-multicol-017 */
        const val M017 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"ColumnCount","data":5},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":450}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"BlockSize","data":{"px":50}},{"type":"Width","data":{"type":"length","px":50}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__1","name":"t__1__0__1","properties":[{"type":"ColumnSpan","data":"ALL"},{"type":"BlockSize","data":{"px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"BlockSize","data":{"px":180}},{"type":"Width","data":{"type":"length","px":180}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__3","name":"t__1__0__3","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a"}},{"type":"InlineSize","data":{"px":10}},{"type":"BlockSize","data":{"px":90}},{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__4","name":"t__1__0__4","properties":[{"type":"BlockSize","data":{"px":130}},{"type":"Width","data":{"type":"length","px":130}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__5","name":"t__1__0__5","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":10}},{"type":"Left","data":{"px":130}},{"type":"Width","data":{"type":"length","px":90}},{"type":"Height","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}}]}"""

        /** css-anchor-position/anchor-position-multicol-colspan-003 */
        const val COLSPAN003 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Position","data":"RELATIVE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"ColumnCount","data":5},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"InlineSize","data":{"px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0}}}],"slot":{"parent":"t__1"}},{"id":"t__1__0__0","name":"t__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BlockSize","data":{"px":70}},{"type":"Width","data":{"type":"length","px":70}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__0__0","name":"t__1__0__0__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__0__1","name":"t__1__0__0__1","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a"}},{"type":"Position","data":"ABSOLUTE"},{"type":"InlineSize","data":100},{"type":"BlockSize","data":{"px":40}},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":40}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__0"}},{"id":"t__1__0__1","name":"t__1__0__1","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"ColumnSpan","data":"ALL"},{"type":"BlockSize","data":{"px":20}},{"type":"BorderInlineStartWidth","data":{"px":20}},{"type":"BorderInlineEndWidth","data":{"px":20}},{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":60}},{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__3","name":"t__1__0__3","properties":[{"type":"BlockSize","data":{"px":60}},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__4","name":"t__1__0__4","properties":[{"type":"BlockSize","data":{"px":180}},{"type":"Width","data":{"type":"length","px":180}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__0__5","name":"t__1__0__5","properties":[{"type":"BlockSize","data":{"px":60}},{"type":"Width","data":{"type":"length","px":60}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":20}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":60}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1"}}]}"""

        /** css-anchor-position/anchor-position-grid-001 */
        const val GRID001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1","name":"t__1","properties":[{"type":"ColumnCount","data":3},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":620}},{"type":"Height","data":{"type":"length","px":100}}]},{"id":"t__1__0","name":"t__1__0","properties":[{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":200}}],"slot":{"parent":"t__1"}},{"id":"t__1__1","name":"t__1__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":2,"tracks":[{"px":100}]}]},{"type":"GridTemplateRows","data":[{"px":50},{"px":100}]},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":150}}],"slot":{"parent":"t__1"}},{"id":"t__1__1__0","name":"t__1__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__0__0","name":"t__1__1__0__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"t__1__1__0"},"meta":{"sourceTag":"br"}},{"id":"t__1__1__1","name":"t__1__1__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__1__0","name":"t__1__1__1__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"t__1__1__1"},"meta":{"sourceTag":"br"}},{"id":"t__1__1__2","name":"t__1__1__2","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__2__0","name":"t__1__1__2__0","properties":[{"type":"Display","data":"INLINE"}],"slot":{"parent":"t__1__1__2"},"meta":{"sourceTag":"br"}},{"id":"t__1__1__3","name":"t__1__1__3","properties":[{"type":"AnchorName","data":{"type":"single","name":"--a1"}},{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Width","data":{"type":"length","px":86}},{"type":"Height","data":{"type":"length","px":88}},{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":6}},{"type":"BorderBottomWidth","data":{"px":7}},{"type":"BorderLeftWidth","data":{"px":8}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__4","name":"t__1__1__4","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":8}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__5","name":"t__1__1__5","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":6}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Bottom","data":{"px":0}},{"type":"Left","data":{"px":94}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__6","name":"t__1__1__6","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":5}},{"type":"Left","data":{"px":0}},{"type":"Bottom","data":{"px":95}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}},{"id":"t__1__1__7","name":"t__1__1__7","properties":[{"type":"GridColumnStart","data":{"type":"number","number":2}},{"type":"GridRowStart","data":{"type":"number","number":2}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":7}},{"type":"Bottom","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0}}}],"slot":{"parent":"t__1__1"}}]}"""

        /** css-anchor-position/anchor-position-multicol-008: the box that is lifted to the page, with the writing mode it brings along. */
        const val LIFTED008 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"t__1__0__2","name":"t__1__0__2","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":20}},{"type":"Top","data":{"px":72}},{"type":"Width","data":{"type":"length","px":80}},{"type":"Height","data":{"type":"length","px":100}},{"type":"WritingMode","data":"VERTICAL_RL"}]},{"id":"t__1__0__2__0","name":"t__1__0__2__0","properties":[{"type":"BlockSize","data":{"px":30}},{"type":"InlineSize","data":{"px":100}},{"type":"Width","data":{"type":"length","px":30}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.502,"b":0}}}],"slot":{"parent":"t__1__0__2"}}]}"""
    }
}
