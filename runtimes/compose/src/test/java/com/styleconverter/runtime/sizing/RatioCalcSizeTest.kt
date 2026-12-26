package com.styleconverter.runtime.sizing

// Wave 58 (L2 U7). Every property list is one box of the corpus test named, as
// the extractor writes it (wave57-final), without its colours.
//
// Must fail without the ratio basis in SizingApplier: the first test; with the
// ratio clause out of autoMarginAlignment: the last one.

import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class RatioCalcSizeTest {

    private fun box(json: String) = Json.parseToJsonElement(json).jsonArray.map { it.jsonObject }
        .map { IRProperty(it.getValue("type").jsonPrimitive.content, it.getValue("data")) }

    /** The border box that the live sizing chain gives an empty box in a 358 px column. */
    private fun size(json: String): Pair<Int, Int> {
        val config = SizingExtractor.extractSizingConfig(box(json).map { it.type to it.data }, wptCaptureMode = true)
        val chain = SizingApplier.applySizing(Modifier, config)
            .foldOut(emptyList<Modifier.Element>()) { e, all -> all + e }                   // innermost first
        val placed = chain.fold<Modifier.Element, Measurable>(Box(null, null)) { inner, e -> Box(e, inner) }
            .measure(Constraints(maxWidth = 358))
        return placed.width to placed.height
    }

    @Test
    fun `auto in calc-size is the size the ratio gives`() {
        assertEquals("calc-size-aspect-ratio-001", 100 to 100, size("""[{"type":"AspectRatio","data":{"ratio":{"w":1,"h":2},"normalizedRatio":0.5}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"calc-size","basis":"auto","factor":1,"offsetPx":50,"original":"calc-size(auto, size + 50px)"}}]"""))
        assertEquals("calc-size-aspect-ratio-002", 100 to 100, size("""[{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"calc-size","basis":"auto","factor":1,"offsetPx":50,"original":"calc-size(auto, size + 50px)"}}]"""))
    }

    @Test
    fun `auto margins centre a box whose width comes from a ratio`() {
        val box = box("""[{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"MarginRight","data":"auto"},{"type":"MarginLeft","data":"auto"}]""")
        assertEquals(Alignment.TopCenter, ComponentRenderer.autoMarginAlignment(box))
        assertEquals(null, ComponentRenderer.autoMarginAlignment(box.filter { it.type != "Height" }))
    }

    /** One modifier around [inner]; without a layout step of its own it passes the measure on. */
    private inner class Box(private val e: Modifier.Element?, private val inner: Measurable?) : Measurable, Placeable() {
        override val parentData: Any? = null
        override fun measure(constraints: Constraints): Placeable {
            val step = (e as? LayoutModifier) ?: e?.let { node(it) }
            val result = when (step) {
                is LayoutModifier -> with(step) { scope.measure(inner!!, constraints) }
                is LayoutModifierNode -> with(step) { scope.measure(inner!!, constraints) }
                else -> inner?.measure(constraints)?.let { scope.layout(it.width, it.height) {} }
                    ?: scope.layout(constraints.minWidth, constraints.minHeight) {}
            }
            measuredSize = IntSize(result.width, result.height)
            measurementConstraints = constraints
            return this
        }
        override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
        override fun minIntrinsicWidth(height: Int) = 0
        override fun maxIntrinsicWidth(height: Int) = 0
        override fun minIntrinsicHeight(width: Int) = 0
        override fun maxIntrinsicHeight(width: Int) = 0
        override fun placeAt(
            position: IntOffset, zIndex: Float,
            layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?,
        ) = Unit
    }

    /** Modifier.layout and height() are elements that create a layout node. */
    private fun node(e: Modifier.Element): Any? = e.javaClass.methods
        .firstOrNull { it.name == "create" && it.parameterCount == 0 }
        ?.let { it.isAccessible = true; it.invoke(e) }

    private val scope = object : MeasureScope {
        override val density = 1f
        override val fontScale = 1f
        override val layoutDirection = LayoutDirection.Ltr
    }
}
