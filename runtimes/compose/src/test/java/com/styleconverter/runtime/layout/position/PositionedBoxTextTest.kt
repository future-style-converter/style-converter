package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.ComponentRenderer.DisplayType
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.table.TableBoxTree
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 — the own text of a `position: relative` box shares its origin with
 * children that are all placed by their insets ([PositionedBoxText]). Wires are
 * the wave57-probe per-test IR: ch-unit-001's second box verbatim, the table
 * cell of abspos-container-change-dynamic-001 without its zero-valued bake.
 */
class PositionedBoxTextTest {

    /** Decode + slot-compose as the harness does; the first root. */
    private fun root(componentsJson: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(
        """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).first()

    private fun with(c: IRComponent, change: (IRComponent) -> IRComponent) = c.children!!.map(change)

    @Test
    fun `the text of both corpus boxes stands in the Box of the positioned child`() {
        for (wire in listOf(CH_UNIT, CELL)) {
            val box = root(wire)
            assertFalse(box._text.isNullOrEmpty())
            assertTrue(PositionedBoxText.sharesOrigin(box.children))
            // Neither box declares `display: block`: ch-unit-001's declares none
            // and the td says TABLE_CELL. Both have to resolve to block flow,
            // or the renderer never asks the rule above.
            assertEquals(DisplayType.BLOCK, displayOf(box))
            assertTrue(ComponentRenderer.textStandsInPositionedBox(displayOf(box), box))
        }
    }

    @Test
    fun `another display or position keeps the text above the Box`() {
        val box = root(CH_UNIT)
        // The text of a flex box is an item of its own.
        val flex = box.copy(properties = box.properties + IRProperty("Display", JsonPrimitive("FLEX")))
        assertFalse(ComponentRenderer.textStandsInPositionedBox(displayOf(flex), flex))
        // Without `position: relative` there is no Box for the text to go to.
        val static = box.copy(properties = box.properties.filter { it.type != "Position" })
        assertFalse(ComponentRenderer.textStandsInPositionedBox(displayOf(static), static))
    }

    /** What the renderer resolves [c]'s display to. It turns a BLOCK into a TABLE
     *  afterwards for one role only, so that role is ruled out here. */
    private fun displayOf(c: IRComponent): DisplayType {
        assertFalse(TableBoxTree.roleOf(c, useUaTagDefaults = true) == TableBoxTree.Role.TABLE)
        return ComponentRenderer.extractDisplayConfig(c.properties).type
    }

    @Test
    fun `a child without a block inset keeps its static position after the text`() {
        val box = root(CELL)
        val left = with(box) { c -> c.copy(properties = c.properties.filter { it.type != "Top" }) }
        assertFalse(PositionedBoxText.sharesOrigin(left))
        // One such child is enough: the Box holds them all.
        assertFalse(PositionedBoxText.sharesOrigin(box.children!! + left))
    }

    @Test
    fun `an in-flow child and an empty list keep the column`() {
        val box = root(CH_UNIT)
        val inFlow = with(box) { c -> c.copy(properties = c.properties.filter { it.type != "Position" }) }
        assertFalse(PositionedBoxText.sharesOrigin(inFlow))
        assertFalse(PositionedBoxText.sharesOrigin(emptyList()))
        assertFalse(PositionedBoxText.sharesOrigin(null))
    }

    @Test
    fun `the renderer emits the text once, inside the Box, before the children`() {
        // Two call sites, one per branch of the same flag.
        assertEquals(1, Regex("""if \(!textInPositionedBox\) leadingText\(\)""").findAll(renderer).count())
        assertEquals(1, Regex("""if \(textInPositionedBox\) leadingText\(\)""").findAll(renderer).count())
        assertTrue(renderer.contains(
            "val textInPositionedBox = textStandsInPositionedBox(displayConfig?.type, component)"))
        val box = renderer.indexOf("Box(modifier = heightModifier.fillMaxSize())")
        val backdrop = renderer.indexOf(".background(negativeZBackdrop)")
        val text = renderer.indexOf("if (textInPositionedBox) leadingText()")
        val children = renderer.indexOf("RenderAbsoluteChild(child, verticalFlowStart,")
        assertTrue(box in 1 until backdrop && backdrop < text && text < children)
    }

    /** The renderer's text: a composable cannot run in this module's JVM tests. */
    private val renderer: String by lazy {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        val CH_UNIT = """
            {"id":"wpt__css-values__ch-unit-001__2-168","name":"wpt__css-values__ch-unit-001__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","original":{"v":10,"u":"CH"}}},{"type":"Width","data":"auto"},{"type":"Float","data":"LEFT"}],"text":"00000","meta":{"runs":[{"child":"ch-unit-001__2__0"},{"text":"00000"}]}},
            {"id":"ch-unit-001__2__0-169","name":"ch-unit-001__2__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Top","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","original":{"v":5,"u":"CH"}}}],"slot":{"parent":"wpt__css-values__ch-unit-001__2-168"},"meta":{"sourceTag":"span"}}
        """.trimIndent()
        val CELL = """
            {"id":"abspos-container-change-dynamic-001__0__0__0__1-054","name":"abspos-container-change-dynamic-001__0__0__0__1","properties":[{"type":"Position","data":"RELATIVE"},{"type":"PaddingTop","data":{"px":1}},{"type":"PaddingLeft","data":{"px":1}},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":10.4688}},{"type":"Height","data":{"type":"length","px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"TABLE_CELL"}],"text":"B","meta":{"sourceTag":"td","runs":[{"text":"B"},{"child":"abspos-container-change-dynamic-001__0__0__0__1__0"}]}},
            {"id":"abspos-container-change-dynamic-001__0__0__0__1__0-055","name":"abspos-container-change-dynamic-001__0__0__0__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":{"r":0,"g":255,"b":0}}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"abspos-container-change-dynamic-001__0__0__0__1-054"}}
        """.trimIndent()
    }
}
