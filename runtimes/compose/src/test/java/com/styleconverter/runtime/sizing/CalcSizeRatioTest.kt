package com.styleconverter.runtime.sizing

// Wave 58 lane L27: calc-size() on a box with `aspect-ratio`, through the live
// chain. Declarations from the per-test IR of WPT css-values/calc-size/
// calc-size-aspect-ratio-001..005 (run wave57-final). Each page shows a green
// square of 100 by 100. The iOS twin draws them (CalcSizeLayoutRasterTests).

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class CalcSizeRatioTest {

    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun px(type: String, v: Int) = prop(type, """{"type":"length","px":$v}""")
    private fun calc(type: String, offset: Int) =
        prop(type, """{"type":"calc-size","basis":"auto","factor":1,"offsetPx":$offset}""")
    private fun ratio(w: Int, h: Int) =
        prop("AspectRatio", """{"ratio":{"w":$w,"h":$h},"normalizedRatio":${w.toDouble() / h}}""")

    private val scope = object : IntrinsicMeasureScope {
        override val density = 1f
        override val fontScale = 1f
        override val layoutDirection = LayoutDirection.Ltr
    }

    /** Content of a fixed size, the pages' inner box (0 = no inner box). */
    private class Content(val width: Int, val height: Int) : IntrinsicMeasurable {
        override val parentData: Any? = null
        override fun minIntrinsicWidth(height: Int) = width
        override fun maxIntrinsicWidth(height: Int) = width
        override fun minIntrinsicHeight(width: Int) = height
        override fun maxIntrinsicHeight(width: Int) = height
    }

    private fun elements(properties: List<IRProperty>): List<Modifier.Element> =
        StyleApplier.applyProperties(properties, null, wptCaptureMode = true)
            .foldIn(emptyList()) { acc, e -> acc + e }

    /** What the box's calc-size node asks for around [content]. */
    private fun used(properties: List<IRProperty>, content: Content, width: Boolean): Int {
        val node = elements(properties).single { it.javaClass.simpleName.startsWith("CalcSize") } as LayoutModifier
        return with(node) {
            if (width) scope.minIntrinsicWidth(content, 100) else scope.minIntrinsicHeight(content, 100)
        }
    }

    @Test
    fun `the ratio size is the auto basis of a preferred size`() {
        // 001: 100 high at 1 to 2 makes 50, plus 50. 002 is the same on the other axis.
        assertEquals(100, used(listOf(ratio(1, 2), px("Height", 100), calc("Width", 50)), Content(0, 0), width = true))
        assertEquals(100, used(listOf(ratio(2, 1), px("Width", 100), calc("Height", 50)), Content(0, 0), width = false))
    }

    @Test
    fun `the minimum of a ratio box is its content size`() {
        // 003: content 150 less 50 beats the ratio size 50. 004 and 005: the width.
        assertEquals(100, used(listOf(ratio(2, 1), px("Width", 100), calc("MinHeight", -50)), Content(0, 150), width = false))
        assertEquals(100, used(listOf(ratio(1, 2), px("Height", 100), calc("MinWidth", -50)), Content(150, 0), width = true))
        // Without content the ratio size stays.
        assertEquals(50, used(listOf(ratio(2, 1), px("Width", 100), calc("MinHeight", -50)), Content(0, 0), width = false))
    }

    @Test
    fun `no aspect-ratio node resizes the box again`() {
        val chain = elements(listOf(ratio(2, 1), px("Width", 100), calc("MinHeight", -50)))
        assertFalse(chain.any { it.javaClass.simpleName.contains("AspectRatio") })
    }

    @Test
    fun `the ratio needs a definite other axis`() {
        assertEquals(50, CalcSizeMath.ratioPx(0.5, LengthValue.Exact(100.0), widthAxis = true))
        assertEquals(50, CalcSizeMath.ratioPx(2.0, LengthValue.Exact(100.0), widthAxis = false))
        assertNull(CalcSizeMath.ratioPx(2.0, null, widthAxis = false))
        assertNull(CalcSizeMath.ratioPx(null, LengthValue.Exact(100.0), widthAxis = false))
        assertNull(CalcSizeMath.ratioPx(0.0, LengthValue.Exact(100.0), widthAxis = false))
    }
}
