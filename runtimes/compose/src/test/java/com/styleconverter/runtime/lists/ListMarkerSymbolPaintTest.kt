package com.styleconverter.runtime.lists

// Wave 56 (lane L4, U5) — what ListMarkerSymbol.paint DOES to the marker box: the width
// it reports (that is what moves the item's text) and where the ink lands inside it.
// Plain JVM: the modifier's two nodes are created and run by hand, on a fake glyph and
// a recording draw scope (the BehindContentBorderTest P5 idiom). The SwiftUI twin of
// both halves is the raster pair in ListMarkerSymbolMetricsTests.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import java.lang.reflect.Proxy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListMarkerSymbolPaintTest {

    /** A symbol glyph as a font would measure it: 10x20, no baseline needed here. */
    private class Glyph : Placeable(), Measurable {
        init { measuredSize = IntSize(10, 20) }
        override val parentData: Any? = null
        override fun measure(constraints: Constraints): Placeable = this
        override fun get(alignmentLine: AlignmentLine): Int = AlignmentLine.Unspecified
        override fun placeAt(
            position: IntOffset, zIndex: Float,
            layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?
        ) = Unit
        // The width pin measures the glyph once and asks no intrinsics.
        override fun minIntrinsicWidth(height: Int) = 10
        override fun maxIntrinsicWidth(height: Int) = 10
        override fun minIntrinsicHeight(width: Int) = 20
        override fun maxIntrinsicHeight(width: Int) = 20
    }

    /** The modifier under test, at 16px on a 1x screen. */
    private fun paint(type: ListStyleType, glyph: String, hangsOutside: Boolean?): List<Modifier.Node> =
        ListMarkerSymbol.paint(type, glyph, 16f, Color.Black, hangsOutside)
            .foldIn(listOf<Modifier.Node>()) { acc, e -> acc + (e as ModifierNodeElement<*>).create() }

    /** The width the marker box reports to the row; the glyph's own without a pin. */
    private fun boxWidth(nodes: List<Modifier.Node>): Int {
        val scope = object : MeasureScope {
            override val density = 1f
            override val fontScale = 1f
            override val layoutDirection = LayoutDirection.Ltr
        }
        val pin = nodes.filterIsInstance<LayoutModifierNode>().singleOrNull() ?: return Glyph().width
        return with(pin) { scope.measure(Glyph(), Constraints()) }.width
    }

    /** The packed x of an Offset / Size, as the inline-class ABI hands it over. */
    private fun x(v: Any?): Float = Float.fromBits(((v as Long) ushr 32).toInt())

    /** The left and right edge of the ink drawn in a [width]x20 box. */
    private fun ink(nodes: List<Modifier.Node>, width: Float, direction: LayoutDirection): Pair<Float, Float> {
        var edges: Pair<Float, Float>? = null
        val packed = (width.toRawBits().toLong() shl 32) or (20f.toRawBits().toLong() and 0xFFFFFFFFL)
        val type = ContentDrawScope::class.java
        val scope = type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, m, a ->
            // Value-class members carry a `-xxxx` suffix; the base name is enough.
            when (val name = m.name.substringBefore('-')) {
                "getDensity" -> 1f
                "getSize" -> packed
                "getLayoutDirection" -> direction
                // drawRect(color, topLeft, size, …)
                "drawRect" -> { edges = x(a[1]) to x(a[1]) + x(a[2]); null }
                // drawCircle(color, radius, center, …)
                "drawCircle" -> { val r = a[1] as Float; edges = x(a[2]) - r to x(a[2]) + r; null }
                // Above all drawContent: the glyph's own ink must never appear.
                else -> throw AssertionError("unexpected draw call $name")
            }
        })
        with(nodes.filterIsInstance<DrawModifierNode>().single()) { scope!!.draw() }
        return requireNotNull(edges) { "nothing was drawn" }
    }

    @Test
    fun `the marker box takes the symbol's width, not the glyph's`() {
        // The caller adds the 4px gap: text 22px after an inside symbol's origin (the
        // reference row of change-list-style-type-001), an outside one hangs by 17px.
        assertEquals(18, boxWidth(paint(ListStyleType.SQUARE, "■", hangsOutside = false)))
        assertEquals(13, boxWidth(paint(ListStyleType.SQUARE, "■", hangsOutside = true)))
        // Alone on its line nothing follows the marker: the glyph's box stays.
        assertEquals(10, boxWidth(paint(ListStyleType.SQUARE, "■", hangsOutside = null)))
    }

    /** Every layout node of a chain, outermost first, run around the glyph. */
    private fun chainWidth(chain: Modifier): Int {
        val scope = object : MeasureScope {
            override val density = 1f
            override val fontScale = 1f
            override val layoutDirection = LayoutDirection.Ltr
        }
        // Innermost node measures the glyph, each outer one the box inside it.
        val nodes = chain.foldIn(listOf<Modifier.Node>()) { acc, e -> acc + (e as ModifierNodeElement<*>).create() }
            .filterIsInstance<LayoutModifierNode>()
        return nodes.foldRight(Glyph() as Measurable) { node, inner ->
            object : Measurable by inner {
                override fun measure(constraints: Constraints): Placeable {
                    val r = with(node) { scope.measure(inner, constraints) }
                    return object : Placeable() {
                        init { measuredSize = IntSize(r.width, r.height) }
                        override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
                        override fun placeAt(
                            position: IntOffset, zIndex: Float,
                            layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?
                        ) = Unit
                    }
                }
            }
        }.measure(Constraints()).width
    }

    @Test
    fun `an inside symbol and its gap put the text 22px in`() {
        // Wave 57 (L9 U1): the whole chain, not the paint alone. The gap used to
        // sit inside the fixed 18px box and vanish (text at 74, reference 78).
        val square = ListMarkerSymbol.paint(ListStyleType.SQUARE, "■", 16f, Color.Black, hangsOutside = false)
        assertEquals(22, chainWidth(ListMarkerSuffixGap.insideBox("■", isString = false, symbol = square)))
        // A text marker has no symbol box: the glyph's own width plus the gap.
        assertEquals(14, chainWidth(ListMarkerSuffixGap.insideBox("1.", isString = false, symbol = Modifier)))
        // A string marker carries its own spaces.
        assertEquals(10, chainWidth(ListMarkerSuffixGap.insideBox("x ", isString = true, symbol = Modifier)))
    }

    @Test
    fun `the ink sits at the box's start edge, mirrored in an rtl list`() {
        // disclosure-styles has both directions, with inside discs on the natives.
        for ((type, glyph) in listOf(ListStyleType.DISC to "•", ListStyleType.SQUARE to "■")) {
            val nodes = paint(type, glyph, hangsOutside = false)
            assertEquals(type.name, 0f to 5f, ink(nodes, 18f, LayoutDirection.Ltr))
            assertEquals(type.name, 13f to 18f, ink(nodes, 18f, LayoutDirection.Rtl))
        }
        // The hollow circle's path runs half a stroke inside the same 5px extent.
        val circle = paint(ListStyleType.CIRCLE, "○", hangsOutside = false)
        assertEquals(0.5f to 4.5f, ink(circle, 18f, LayoutDirection.Ltr))
        assertEquals(13.5f to 17.5f, ink(circle, 18f, LayoutDirection.Rtl))
    }

    @Test
    fun `the renderer tells the symbol where its marker sits`() {
        // Source pin (no Compose UI test here, see ListMarkerSuffixGapRowSeamTest):
        // without this argument the width pin above is never installed.
        val rel = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, rel).exists()) dir = dir.parentFile
        // Line comments go first, so prose never satisfies the pin.
        val code = File(requireNotNull(dir) { "repo root not found" }, rel).readText()
            .replace(Regex("""//[^\n]*"""), " ")
        assertTrue(
            "ListMarkerSymbol.paint is not told the marker's position",
            Regex("""hangsOutside\s*=\s*ListMarkerRow\.hangsOutside\(listConfig\?\.listStylePosition\)""")
                .containsMatchIn(code)
        )
    }
}
