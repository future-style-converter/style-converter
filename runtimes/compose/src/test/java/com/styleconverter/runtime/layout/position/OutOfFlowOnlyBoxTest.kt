package com.styleconverter.runtime.layout.position

// Wave 56 (lane L10, U6), wave 58 (L2 U2) — an auto-height box with only
// out-of-flow children is 0 tall (CSS 2.1 §10.6.3). Property lists are
// verbatim from the converted corpus documents each test names.

import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutOfFlowOnlyBoxTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** css-transforms/css-scale-of-clip-path `__0`. */
    private val scaled = listOf(
        p("Transform", """{"type":"functions","list":[{"fn":"scale","x":0.25,"y":0.25}]}"""),
        p("Position", "\"RELATIVE\""),
        p("Left", """{"px":-200}"""),
    )

    @Test fun `css-scale-of-clip-path - the scaled box collapses`() {
        assertTrue(OutOfFlowOnlyBox.collapses(scaled, hasText = false, childrenOutOfFlow = listOf(true, true)))
    }

    @Test fun `any in-flow content or own height keeps the box`() {
        assertFalse(OutOfFlowOnlyBox.collapses(scaled, false, listOf(true, false)))
        assertFalse(OutOfFlowOnlyBox.collapses(scaled, true, listOf(true)))
        assertFalse(OutOfFlowOnlyBox.collapses(scaled, false, emptyList()))
        val tall = scaled + p("Height", """{"type":"length","px":100}""")
        assertFalse(OutOfFlowOnlyBox.collapses(tall, false, listOf(true)))
    }

    /** Wave 58 (L2 U2): the wave 56 pin said the opposite, for want of a measurement. */
    @Test fun `a box without a transform collapses too`() {
        val plain = scaled.filterNot { it.type == "Transform" }
        assertTrue(OutOfFlowOnlyBox.collapses(plain, false, listOf(true)))
        assertTrue(OutOfFlowOnlyBox.collapses(plain + p("Height", "\"auto\""), false, listOf(true)))
        // backface-visibility-hidden-001's `.card` is not relative.
        assertFalse(OutOfFlowOnlyBox.collapses(
            listOf(p("TransformStyle", "\"PRESERVE_3D\"")), false, listOf(true, true)))
    }

    /** column-balancing-with-span-and-oof-001: 100 px of flow beside a 200 px
     *  absolute box. Seen failing with `reportsNoHeight` ignored. */
    @Test fun `an absolute child adds no height to an auto-height box`() {
        assertTrue(OutOfFlowOnlyBox.autoHeight(listOf(p("Position", "\"RELATIVE\""))))
        assertFalse(OutOfFlowOnlyBox.autoHeight(
            listOf(p("Position", "\"RELATIVE\""), p("Height", """{"type":"length","px":100}"""))))
        fun height(flat: Boolean) = measureThrough(
            ComponentRenderer.absposOverflowMeasure(reportsNoHeight = flat), scope, content()).height
        assertEquals(0 to 671, height(true) to height(false))
    }

    @Test fun `the modifier reports zero height and keeps the content at the top`() {
        val result = measureThrough(OutOfFlowOnlyBox.zeroHeight(), scope, content())
        assertEquals(374 to 0, result.width to result.height)
    }

    /** Content as tall as the first 671 px circle; only its size is asserted. */
    private fun content() = object : Measurable, Placeable() {
            override val parentData: Any? = null
            override fun measure(constraints: Constraints): Placeable {
                measuredSize = IntSize(374, 671)
                measurementConstraints = constraints
                return this
            }
            override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
            override fun minIntrinsicWidth(height: Int) = 374
            override fun maxIntrinsicWidth(height: Int) = 374
            override fun minIntrinsicHeight(width: Int) = 671
            override fun maxIntrinsicHeight(width: Int) = 671
            override fun placeAt(
                position: IntOffset, zIndex: Float,
                layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?,
            ) = Unit
        }

    private val scope = object : MeasureScope {
            override val density = 1f
            override val fontScale = 1f
            override val layoutDirection = LayoutDirection.Ltr
        }

    /** Runs the modifier's measure block, whichever node type carries it. */
    private fun measureThrough(
        modifier: androidx.compose.ui.Modifier, scope: MeasureScope, content: Measurable,
    ): MeasureResult {
        val constraints = Constraints(maxWidth = 374)
        // Modifier.layout is an element that creates a LayoutModifierNode.
        val element = modifier.foldIn<androidx.compose.ui.Modifier.Element?>(null) { _, e -> e }!!
        val create = element.javaClass.methods.first { it.name == "create" && it.parameterCount == 0 }
        create.isAccessible = true
        val node = create.invoke(element) as androidx.compose.ui.node.LayoutModifierNode
        return with(node) { scope.measure(content, constraints) }
    }

    @Test fun `the renderer collapses the positioned-container Box`() {
        val src = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
            .readText().replace(Regex("\\s+"), " ")
        assertTrue(src.contains("OutOfFlowOnlyBox.collapses( component.properties,"))
        assertTrue(src.contains("Box(modifier = heightModifier.fillMaxSize())"))
        assertTrue(src.contains("RenderAbsoluteChild(child, verticalFlowStart, outOfFlowIsFlat"))
    }
}
