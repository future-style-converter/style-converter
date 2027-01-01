package com.styleconverter.runtime.layout.position

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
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
import com.styleconverter.runtime.color.PageWindow
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Wave 63: the frame comes to rest. A line that asks a sticky label for its baseline (two `inline-block` beside each
 * other) has Compose place the label twice in a frame: once for the answer, without coordinates, once for the picture.
 * A box that then stands at two places is a new baseline each time, and the line was measured again without end.
 */
class StickyNodeTest {

    /** What Compose hears about the box: its place in the layout, and the shift of its layer. */
    private class Content : Placeable() {
        val places = mutableListOf<IntOffset>()
        var drawn = IntOffset.Zero
        init { measuredSize = IntSize(90, 40) }
        override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
        override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (GraphicsLayerScope.() -> Unit)?) {
            val layer = GraphicsLayerScope().also { layerBlock?.invoke(it) }
            places += position
            drawn = position + IntOffset(layer.translationX.toInt(), layer.translationY.toInt())
        }
    }

    private class Scope(private val at: LayoutCoordinates?) : Placeable.PlacementScope() {
        override val parentWidth = 300
        override val parentLayoutDirection = LayoutDirection.Ltr
        override val coordinates get() = at
    }

    /** One layout of the node round [content]: its placement, to be run as often as Compose does. */
    private fun laidOut(node: LayoutModifierNode, content: Placeable): Placeable.PlacementScope.() -> Unit {
        var placement: Placeable.PlacementScope.() -> Unit = {}
        val scope = object : MeasureScope {
            override val layoutDirection = LayoutDirection.Ltr
            override val density = 1f
            override val fontScale = 1f
            override fun layout(width: Int, height: Int, alignmentLines: Map<AlignmentLine, Int>, placementBlock: Placeable.PlacementScope.() -> Unit): MeasureResult {
                placement = placementBlock
                return object : MeasureResult {
                    override val width = width
                    override val height = height
                    override val alignmentLines = alignmentLines
                    override fun placeChildren() {}
                }
            }
        }
        val measurable = object : Measurable {
            override val parentData = null
            override fun measure(constraints: Constraints) = content
            override fun minIntrinsicWidth(height: Int) = 0
            override fun maxIntrinsicWidth(height: Int) = 0
            override fun minIntrinsicHeight(width: Int) = 0
            override fun maxIntrinsicHeight(width: Int) = 0
        }
        with(node) { scope.measure(measurable, Constraints()) }
        return placement
    }

    @Test
    fun `a line that asks for its baseline finds it at one place`() {
        val scroll = ScrollState(0)
        val page = StickyPages.page("""{"type":"Position","data":"STICKY"},{"type":"Top","data":{"px":10}}""", PageWindow(300f, 400f, scroll))
        with(StickyPages) { page.ground("block").placed(StickyPages.Place(Offset.Zero, IntSize(300, 600))) }
        val slot = StickySlot("label", page, page.plan.boxes.getValue("label"), level = 0f, isOwn = false, own = { Rect(0f, 0f, 90f, 40f) })
        @Suppress("UNCHECKED_CAST")
        val node = (slot.modifier as ModifierNodeElement<*>).create() as LayoutModifierNode
        val content = Content()
        val placement = laidOut(node, content)
        val here = StickyPages.Place(Offset(0f, 0f), IntSize(90, 40))
        Scope(here).placement()
        assertEquals("ten below the edge", IntOffset(0, 10), content.drawn)
        Scope(null).placement()
        assertEquals("asked for the baseline: it stays", IntOffset(0, 10), content.drawn)
        Scope(here).placement()
        assertEquals("one place, whoever asks", setOf(IntOffset.Zero), content.places.toSet())
    }
}
