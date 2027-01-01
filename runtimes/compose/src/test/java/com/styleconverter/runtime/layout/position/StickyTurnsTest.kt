package com.styleconverter.runtime.layout.position

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 63: which boxes a block draws again over its sticky child, in which order, and what cuts them (CSS 2.2 appendix E). */
class StickyTurnsTest {

    private fun word(type: String, value: String) = IRProperty(type, JsonPrimitive(value))
    private fun px(type: String, n: Int) = IRProperty(type, JsonObject(mapOf("px" to JsonPrimitive(n))))
    private fun z(n: Int) = IRProperty("ZIndex", JsonObject(mapOf("value" to JsonPrimitive(n))))
    private val relative = word("Position", "RELATIVE")
    private fun box(id: String, vararg p: IRProperty, inside: List<IRComponent>? = null) = IRComponent(id = id, name = id, properties = p.toList(), children = inside)
    private fun head(vararg p: IRProperty) = box("head", word("Position", "STICKY"), px("Top", 0), *p)
    private fun turns(vararg children: IRComponent, drawn: (IRComponent) -> Boolean = { true }) =
        StickyTurns.of(null, children.toList(), setOf("head", "foot")) { box, _ -> drawn(box) }
    private fun StickyTurns?.ids() = this?.items?.map { it.id }

    @Test
    fun `a card in a later plain block, however deep, and all that is painted after it`() {
        val main = box("main", inside = listOf(box("list", inside = listOf(box("card", relative)))))
        assertEquals(listOf("card"), turns(head(), main).ids())
        assertEquals("a later sibling stays above it", listOf("card", "foot"), turns(head(), main, box("foot", word("Position", "STICKY"), px("Bottom", 0))).ids())
        assertEquals("the inside of a card is painted with it", listOf("card"),
            turns(head(), box("main", inside = listOf(box("card", relative, inside = listOf(box("deep", relative)))))).ids())
    }

    /** It brings the header in it over the others, so what comes later in a plain block belongs over it too. */
    @Test
    fun `a moved box with a sticky one in it counts like a sticky one`() {
        val moved = box("foot", relative, px("Top", 30), inside = listOf(box("inner")))
        assertEquals(listOf("card"), turns(moved, box("main", inside = listOf(box("card", relative)))).ids())
    }

    @Test
    fun `nothing where the parent's own order is right`() {
        assertNull("the card is a sibling", turns(head(), box("card", relative)))
        assertNull("it comes first", turns(box("main", inside = listOf(box("card", relative))), head()))
        assertNull("the header is higher", turns(head(z(1)), box("main", inside = listOf(box("card", relative)))))
        assertNull("an absolute box is painted by its layer", turns(head(), box("main", inside = listOf(box("badge", word("Position", "ABSOLUTE"))))))
    }

    /** CSS 2.1 §17.4: the caption stands beside the grid, which orders its rows and cells but nothing outside of it. */
    @Test
    fun `the sticky cells of a table are painted after its sticky caption`() {
        fun table(vararg caption: IRProperty) = arrayOf(box("cap", word("Display", "TABLE_CAPTION"), word("Position", "STICKY"), px("Top", 0), *caption),
            box("row", word("Display", "TABLE_ROW"), inside = listOf(box("head", word("Display", "TABLE_CELL"), word("Position", "STICKY"), px("Top", 0)), box("plain", word("Display", "TABLE_CELL")))))
        fun turns(vararg children: IRComponent) = StickyTurns.of(null, children.toList(), setOf("head", "cap")) { _, _ -> true }
        assertEquals(listOf("head"), turns(*table()).ids())
        assertNull("the caption is higher", turns(*table(z(1))))
        assertNull("the grid orders its cells", turns(*table().drop(1).toTypedArray()))
    }

    /** `overflow: auto` cuts nothing off a table (CSS 2.1 §11.1.1, TableOverflow): its sticky head belongs over a bar before it. */
    @Test
    fun `the sticky cells of a table that says overflow auto are painted after the bar before it`() {
        fun table(overflow: String) = box("t", word("Display", "TABLE"), word("OverflowX", overflow), word("OverflowY", overflow), inside = listOf(
            box("row", word("Display", "TABLE_ROW"), inside = listOf(box("th", word("Display", "TABLE_CELL"), word("Position", "STICKY"), px("Top", 0))))))
        assertEquals(listOf("th"), turns(head(), table("AUTO")).ids())
        val cut = requireNotNull(turns(head(), table("HIDDEN")))
        assertEquals("one that cuts is counted", 1 to emptyList<String>(), cut.misplaced to cut.ids())
    }

    /** A bar at the end of its section stays in it; its shadow falls on the next plain box and lies over it. */
    @Test
    fun `a sticky box whose shadow falls on what comes after its section`() {
        val shadow = word("BoxShadow", "0 0 9px")
        fun ids(vararg all: IRComponent): List<String>? = all.toList().let { boxes ->
            StickyTurns.of(null, boxes, emptySet(), StickyPaint.reaching(boxes, boxes.map { StickyPaint.level(it) }, setOf("head"))) { _, _ -> true }.ids() }
        val section = box("section", inside = listOf(box("card", relative), head(shadow)))
        assertEquals(listOf("head"), ids(section, box("next")))
        assertEquals("with all that is painted after it", listOf("head", "badge"), ids(section, box("next", inside = listOf(box("badge", relative)))))
        assertNull("nothing plain comes after it", ids(section, box("next", relative)))
        assertNull("no shadow", ids(box("section", inside = listOf(head())), box("next")))
        assertNull("the section is painted as a whole", ids(box("section", z(1), relative, inside = listOf(head(shadow))), box("next")))
    }

    @Test
    fun `by level, then by document order`() {
        val main = box("main", inside = listOf(box("low", relative, z(-1)), box("high", relative, z(3)), box("card", relative)))
        assertEquals(listOf("card", "high"), turns(head(), main).ids())
    }

    @Test
    fun `what cannot be drawn again is counted, not hidden`() {
        val main = box("main", inside = listOf(box("card", relative), box("word", relative)))
        val some = turns(head(), main) { it.id != "word" }!!
        assertEquals(listOf("card"), some.ids()); assertEquals(1, some.misplaced)
        val round = box("main", word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN"), word("Display", "TABLE"), inside = listOf(box("card", relative)))
        assertEquals("its edge is not known", 1, turns(head(), round)!!.misplaced)
    }

    @Test
    fun `it is cut at the padding edge with the inner corners`() {
        val main = box("main", word("OverflowX", "HIDDEN"), word("OverflowY", "HIDDEN"), px("PaddingLeft", 6), px("BorderLeftWidth", 4), px("BorderTopWidth", 4), word("BorderLeftStyle", "SOLID"), word("BorderTopStyle", "SOLID"),
            px("BorderTopLeftRadius", 10), inside = listOf(box("card", relative)))
        val edge = StickyTurnsLayer.edge(Rect(100f, 50f, 300f, 250f), turns(head(), main)!!.items.single().cuts.single(), density = 2f)
        assertEquals(listOf(88f, 50f, 300f, 250f), listOf(edge.left, edge.top, edge.right, edge.bottom))
        assertEquals(CornerRadius(12f, 12f), edge.topLeftCornerRadius)
        assertEquals(CornerRadius.Zero, edge.bottomRightCornerRadius)
    }

    @Test
    fun `what is drawn again in each frame has a layer outside and one inside`() {
        fun names(m: Modifier) = m.foldIn(emptyList<String>()) { all, it -> all + it.javaClass.simpleName }
        val layer = names(Modifier.graphicsLayer()).single()
        val draws = Modifier.drawBehind { }
        assertEquals(listOf(layer, names(draws).single(), layer), names(StickyTurnsLayer.inLayers(draws)))
    }
}
