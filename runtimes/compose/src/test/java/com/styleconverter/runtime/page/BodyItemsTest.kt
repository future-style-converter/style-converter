package com.styleconverter.runtime.page

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.position.AbsoluteLayer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 63: the margins of the top-level blocks when the body is a flex box or a grid. */
class BodyItemsTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun px(type: String, v: Number) = p(type, """{"px":$v}""")
    private fun word(type: String, v: String) = IRProperty(type, JsonPrimitive(v))
    private fun box(id: String, vararg p: IRProperty, text: String? = "words", children: List<IRComponent>? = null) =
        IRComponent(id = id, name = id, properties = p.toList(), _text = if (children == null) text else null, children = children)

    /** css-flexbox-1 §4.2, css-grid-2 §6.4: 6 and 18 px between two items are 24, in a block 18. */
    @Test fun `margins of items do not meet`() {
        fun gaps(display: String): List<Float> {
            val roots = listOf(IRComponent(id = "body", name = "body", properties = listOf(word("Display", display)), role = "body-root"),
                box("h", px("MarginBottom", 6)), box("place", word("Position", "ABSOLUTE"), px("Top", 0), px("MarginTop", 9)),
                box("x", p("MarginTop", "5"), px("MarginBottom", 10)), box("empty", px("MarginTop", 4), px("MarginBottom", 3), text = null), box("n", px("MarginTop", -2)))
            return collapsedRootStackGapsPx(roots.map { composedRootStackPlan(it, hostActive = true, width = 360f, isItem = bodyHasItems(roots)) })
        }
        for (items in listOf("FLEX", "GRID")) assertEquals(items, listOf(0f, 0f, 6f, 18f, 14f, 1f, 0f), gaps(items))
        assertEquals(listOf(0f, 0f, 6f, 12f, 10f, -2f, 0f), gaps("BLOCK"))
    }

    /** The margin of a header's title stays in the header when that is an item. */
    @Test fun `an item keeps the margins of its children`() {
        val header = box("header", px("MarginBottom", 5), children = listOf(box("title", px("MarginTop", 20), px("MarginBottom", 30))))
        fun plan(isItem: Boolean) = composedRootStackPlan(header, hostActive = false, isItem = isItem).run { topPx to bottomPx }
        assertEquals(20f to 30f, plan(false))
        assertEquals(0f to 5f, plan(true))
    }

    /** The plan above takes no band for them, so the renderer has to keep these margins in the item: it asks from inside of it. */
    @Test fun `the renderer knows them as items`() {
        val inside = AbsoluteLayer.Items(hasItems = true).below(box("item"))
        assertEquals(listOf(true, false), listOf(inside.isItem, inside.below(box("child")).isItem))
        val flow = java.io.File("src/main/java/com/styleconverter/runtime/page/StylePageFlow.kt").readText()
        assertTrue(flow.contains("AbsoluteLayer.Items(hasItems = areItems)"))
    }
}
