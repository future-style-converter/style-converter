package com.styleconverter.runtime.columns

// Wave 56 lane L17 (U4-android-abspos) — an abspos box in a relative child
// of a multicol gets the column width as its percentage base.
//
// Property lists verbatim from tools/titan/runs/wave56-open (css-break
// abspos-in-offset-relpos, abspos-in-opacity-002 and
// abspos-inside-relpos-inside-monolithic, css-multicol
// abspos-multicol-in-second-outer-clipped). wave56-open Android painted no
// green at all in the two that declare a height (f 0.9967, colour veto).

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.core.variables.DynamicValueResolver
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MulticolAbsposWidthTest {

    private fun props(json: String): List<IRProperty> =
        (Json.parseToJsonElement(json) as JsonArray).map {
            val o = it as JsonObject
            IRProperty((o["type"] as JsonPrimitive).content, o.getValue("data"))
        }

    // css-break/abspos-in-offset-relpos: container, relative child, abspos box.
    private val offsetMulticol = props("""[{"type":"ColumnCount","data":2},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"ColumnFill","data":"AUTO"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]""")
    private val offsetRelpos = props("""[{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":25}},{"type":"Height","data":{"type":"length","px":75}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]""")
    private val offsetAbspos = props("""[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-25}},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]""")

    // css-multicol/abspos-multicol-in-second-outer-clipped, the same three.
    private val clippedMulticol = props("""[{"type":"ColumnCount","data":2},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"ColumnFill","data":"AUTO"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]""")
    private val clippedRelpos = props("""[{"type":"Position","data":"RELATIVE"},{"type":"OverflowY","data":"CLIP"},{"type":"Height","data":{"type":"length","px":200}}]""")
    private val clippedAbspos = props("""[{"type":"Position","data":"ABSOLUTE"},{"type":"ColumnCount","data":2},{"type":"Width","data":{"type":"percentage","value":100}},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":200}},{"type":"ColumnFill","data":"AUTO"}]""")

    // css-break/abspos-in-opacity-002: the relative child has no height.
    private val opacityMulticol = props("""[{"type":"ColumnCount","data":5},{"type":"ColumnFill","data":"AUTO"},{"type":"RowGap","data":{"type":"length","px":0}},{"type":"ColumnGap","data":{"type":"length","px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]""")
    private val opacityRelpos = props("""[{"type":"Position","data":"RELATIVE"},{"type":"Opacity","data":{"alpha":0.1,"original":{"type":"number","value":0.1}}}]""")

    // css-break/abspos-inside-relpos-inside-monolithic: one column, and a
    // clipping block between it and the relative box.
    private val monolithicMulticol = props("""[{"type":"ColumnCount","data":1},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]""")
    private val monolithicClip = props("""[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}]""")
    private val monolithicRelpos = props("""[{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","px":60}}]""")

    /** What the renderer publishes for a component's children, in capture. */
    private fun published(properties: List<IRProperty>, parent: ContainingBlock) =
        MulticolAbsposWidth.publish(
            DynamicValueResolver.childContainingBlock(properties, parent, wptCaptureMode = true),
            properties, parent
        )

    private val canvas = ContainingBlock(widthPx = 358f)

    /** The abspos box's Width after the renderer's percentage step. */
    private fun widthPx(abspos: List<IRProperty>, relpos: List<IRProperty>, multicol: List<IRProperty>): Double? {
        val cb = published(relpos, published(multicol, canvas))
        val used = if (cb.widthPx == null) cb.copy(widthPx = cb.absWidthPx) else cb
        val width = ComponentRenderer.resolveOutOfFlowPercentSizes(abspos, used).first { it.type == "Width" }
        return (width.data.jsonObject["px"] as? JsonPrimitive)?.content?.toDouble()
    }

    @Test
    fun `the abspos box of abspos-in-offset-relpos is one column wide`() {
        assertEquals(50.0, widthPx(offsetAbspos, offsetRelpos, offsetMulticol)!!, 0.0)
    }

    @Test
    fun `the abspos multicol in the second outer column is one column wide`() {
        assertEquals(50.0, widthPx(clippedAbspos, clippedRelpos, clippedMulticol)!!, 0.0)
    }

    @Test
    fun `the column width reaches through a plain block`() {
        val clip = published(monolithicClip, published(monolithicMulticol, canvas))
        assertEquals(100f, published(monolithicRelpos, clip).absWidthPx!!, 0f)
        // A box with its own width ends the chain: nothing is guessed below.
        val sized = published(offsetMulticol, published(monolithicMulticol, canvas))
        assertEquals(50f, sized.columnWidthPx!!, 0f)
    }

    @Test
    fun `in-flow children still see an unknown width`() {
        // widthPx is the in-flow channel; it must keep its old answer.
        assertNull(published(offsetRelpos, published(offsetMulticol, canvas)).widthPx)
    }

    @Test
    fun `an auto-height relative child keeps the old answer`() {
        assertNull(published(opacityRelpos, published(opacityMulticol, canvas)).absWidthPx)
    }

    @Test
    fun `outside a multicol nothing is published`() {
        val plain = ContainingBlock(widthPx = 100f)
        val block = DynamicValueResolver.childContainingBlock(offsetRelpos, plain, wptCaptureMode = true)
        assertSame(block, MulticolAbsposWidth.publish(block, offsetRelpos, plain))
    }

    @Test
    fun `the renderer publishes and reads the channel`() {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        val rel = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        while (dir != null && !File(dir, rel).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir) { "repo root not found" }, rel).readText()
        assertTrue(source.contains(".MulticolAbsposWidth.publish(block, effectiveProperties, containingBlock)"))
        assertTrue(source.contains("cb.copy(widthPx = cb.absWidthPx)"))
    }
}
