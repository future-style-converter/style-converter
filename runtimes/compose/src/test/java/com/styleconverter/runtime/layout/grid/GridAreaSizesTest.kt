package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import com.styleconverter.runtime.layout.LineShare
import com.styleconverter.runtime.sizing.BlockFillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.GraphicsLayerScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Wave 61: the sizes of grid items whose shares count from their area, from the declarations of a grid to pixels. The
 * modifiers are measured; the numbers are Chrome's. No composition runs in this suite: what hands the blocks on is
 * pinned in the source, at the end.
 */
class GridAreaSizesTest {

    private fun expr(text: String) = """{"type":"expression","expr":"$text"}"""
    private fun box(vararg own: Pair<String, String>) = IRComponent(id = "b", name = "b", properties = own.map { IRProperty(it.first, Json.parseToJsonElement(it.second)) })
    private fun cell(i: Int, columns: Int = 2, rowSpan: Int = 1) = GridRenderer.PlacedItem(childIndex = i, row = i / columns, col = i % columns, colSpan = 1, rowSpan = rowSpan)

    /** 60px and what is left of 150, rows of 40px and 60px, 10px between them. */
    private val grid = box("GridTemplateColumns" to """[{"px":60},{"fr":1}]""", "GridTemplateRows" to """[{"px":40},{"px":60}]""")
    private val around = ContainingBlock(widthPx = 150f)
    private fun blocks(grid: IRComponent = this.grid, around: ContainingBlock = this.around, items: List<GridRenderer.PlacedItem> = List(4) { cell(it) }) =
        GridCellBlock.blocks(grid, around, items, 10f, 10f, onPage = true)

    /** The pixels of [type] on an item with [value] in the area of [cell]. */
    private fun px(type: String, value: String, cell: Int): Double? {
        val block = blocks().getValue(cell)
        val ctx = DynamicValueResolver.Context(containingBlockWidthPx = block.widthPx, containingBlockHeightPx = block.heightPx, isPage = true)
        return DynamicValueResolver.resolve(listOf(IRProperty(type, Json.parseToJsonElement(value))), emptyMap(), ctx).properties
            .singleOrNull()?.data?.let { (it as JsonObject)["px"] }?.toString()?.toDouble()
    }

    @Test fun widthsOfTheArea() {
        assertEquals(46.0, px("Width", expr("calc(100% - 14px)"), 0)!!, 0.01)
        assertEquals(66.0, px("Width", expr("calc(100% - 14px)"), 1)!!, 0.01)
        assertEquals(6.0, px("PaddingLeft", """{"original":{"v":10,"u":"PERCENT"}}""", 0)!!, 0.01)
        assertEquals(8.0, px("PaddingTop", """{"original":{"v":10,"u":"PERCENT"}}""", 1)!!, 0.01)
    }

    @Test fun heightsOfTheArea() {
        assertEquals(30.0, px("Height", expr("calc(100% - 10px)"), 0)!!, 0.01)
        assertEquals(35.0, px("Height", expr("calc(50% + 5px)"), 3)!!, 0.01)
        assertEquals(20.0, px("MaxHeight", """{"type":"percentage","value":50}""", 0)!!, 0.01)
        assertEquals(50.0, px("MinHeight", expr("calc(100% - 10px)"), 2)!!, 0.01)
    }

    @Test fun theRowsThatNeedNoMeasuring() {
        fun rows(tracks: String, height: Float?, vararg more: Pair<String, String>) = GridCellBlock.rows(box("GridTemplateRows" to tracks, *more), 1, height, 10f)
        assertEquals(listOf(20f, 50f), rows("""[{"px":20},50.0]""", 100f))
        assertEquals(listOf(20f, null), rows("""[{"px":20},50.0]""", null))
        assertEquals(listOf(20f, 20f, 60f), rows("""[{"px":20},{"fr":1},{"fr":3}]""", 120f))
        assertEquals(listOf(null, null), rows("""["auto",{"fr":1}]""", 120f))
        assertEquals(listOf(120f), GridCellBlock.rows(box(), 1, 120f, 0f))
        assertEquals(listOf<Float?>(null), GridCellBlock.rows(box("AlignContent" to "\"START\""), 1, 120f, 0f))
        // Two rows and the gap between them.
        assertEquals(110f, blocks(items = listOf(cell(0, rowSpan = 2))).getValue(0).heightPx)
        assertEquals(null to true, blocks(box()).getValue(0).let { it.heightPx to it.heightInLayout })
    }

    /** `max-width: calc(50% + 5px)` in front of a block that fills: 85 of 160, and a stretched item stops at its `max-height`. */
    @Test fun theLimitsAreMeasured() {
        val wide = BlockFillMaxWidth.modifier(listOf("MaxWidth" to Json.parseToJsonElement(expr("calc(50% + 5px)"))))
        assertEquals(IntSize(85, 40), measured(wide, Constraints(maxWidth = 160, minHeight = 40, maxHeight = 40)))
        fun high(value: String) = measured(GridAreaMaxHeight.modifier(box("MaxHeight" to value).properties), Constraints(minWidth = 70, maxWidth = 70, maxHeight = 40)).height
        assertEquals(20, high("""{"type":"percentage","value":50}"""))
        assertEquals(25, high(expr("calc(50% + 5px)")))
        assertEquals(12, high("""{"type":"length","px":12}"""))
        assertEquals(40, high("""{"type":"length","px":90}"""))
    }

    @Test fun aShareOfAHeightThatOnlyTheLayoutKnows() {
        val inLayout = ContainingBlock(heightInLayout = true)
        val item = box("Height" to expr("calc(50% - 8px)"), "MarginTop" to """{"px":4}""")
        val share = LineShare.of(item, inLayout, isItem = true)!!
        // Its margins stand in the room, too.
        assertEquals(IntSize(70, 26), measured(share, Constraints(maxWidth = 70, maxHeight = 60)))
        // A block has taken them off: 50% of 60 as well.
        assertEquals(IntSize(70, 22), measured(LineShare.of(item, inLayout, isItem = false)!!, Constraints(maxWidth = 70, maxHeight = 56)))
        // Nothing proposed: the content, here 9.
        assertEquals(IntSize(70, 9), measured(share, Constraints(maxWidth = 70)))
        assertNull(LineShare.of(item, ContainingBlock(), true))
        assertNull(LineShare.of(item, inLayout.copy(heightPx = 60f), true))
        assertNull(LineShare.of(box("Height" to """{"type":"percentage","value":50}"""), inLayout, true))
        assertEquals(1, LineShare.filling(item).properties.count { it.type == "Height" })
    }

    /** `height: 50%` of an inline block, which the line measures without a limit. */
    @Test fun aShareOfAnInlineBlock() {
        fun height(display: String, block: Float?) = DynamicValueResolver.resolve(box("Display" to "\"$display\"", "Height" to """{"type":"percentage","value":50}""").properties,
            emptyMap(), DynamicValueResolver.Context(containingBlockHeightPx = block, isPage = true)).properties.last().data.toString()
        assertEquals("""{"type":"length","px":50.0}""", height("INLINE_BLOCK", 100f))
        assertEquals("""{"type":"percentage","value":50}""", height("BLOCK", 100f))
        assertEquals("""{"type":"percentage","value":50}""", height("INLINE_BLOCK", null))
    }

    /** Who hands the blocks to the items, the limit to the fill and the share to the box. */
    @Test fun theWiring() {
        fun source(path: String) = File("src/main/java/com/styleconverter/runtime/$path").readText()
        val grid = source("layout/grid/GridRenderer.kt")
        assertTrue("GridCellBlock.blocks(component, around, placements" in grid)
        assertTrue("LocalContainingBlock provides (blocks[cell.childIndex] ?: around)" in grid)
        assertTrue("GridPageCells.Items(flowChildren, claims, justifyItems, displayConfig.alignItems, blocks)" in grid)
        val cells = source("layout/grid/GridPageCells.kt")
        assertTrue("LocalContainingBlock provides (blocks[i] ?: around)" in cells)
        assertTrue("BlockFillMaxWidth.modifier(pairs).fillMaxWidth()" in cells)
        assertTrue("GridAreaMaxHeight.modifier(child.properties).fillMaxHeight()" in cells)
        val renderer = source("core/renderer/ComponentRenderer.kt")
        assertTrue("LineShare.filling(component), itemModifier.then(lineShare)" in renderer)
        assertTrue("heightInLayout = selfAligned" in renderer)
    }

    // A box that takes the most it is given, and 9 pixels where nothing is.
    private fun measured(modifier: Modifier, constraints: Constraints): IntSize {
        val box = object : Measurable {
            override val parentData: Any? = null
            override fun measure(constraints: Constraints): Placeable = object : Placeable() {
                init { measuredSize = IntSize(if (constraints.hasBoundedWidth) constraints.maxWidth else 9, if (constraints.hasBoundedHeight) constraints.maxHeight else 9) }
                override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
                override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) = Unit
            }
            override fun minIntrinsicWidth(height: Int) = 9
            override fun maxIntrinsicWidth(height: Int) = 9
            override fun minIntrinsicHeight(width: Int) = 9
            override fun maxIntrinsicHeight(width: Int) = 9
        }
        val scope = object : MeasureScope {
            override val density = 1f
            override val fontScale = 1f
            override val layoutDirection = LayoutDirection.Ltr
        }
        // Either form of a layout modifier: the class, or the element that makes a node.
        val result: MeasureResult = when (val element = modifier.foldIn<Modifier.Element?>(null) { found, it -> found ?: it }) {
            is LayoutModifier -> with(element) { scope.measure(box, constraints) }
            is ModifierNodeElement<*> -> with(element.create() as LayoutModifierNode) { scope.measure(box, constraints) }
            else -> error("no layout modifier: $element")
        }
        return IntSize(result.width, result.height)
    }
}
