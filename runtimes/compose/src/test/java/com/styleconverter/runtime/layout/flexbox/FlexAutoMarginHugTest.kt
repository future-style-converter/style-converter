package com.styleconverter.runtime.layout.flexbox

import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.sizing.BlockFillMaxWidth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Wave 59 (lane L8, U2): the free space of a flex line with auto margins is real. Twin: SwiftUI FlexAutoMarginHugTests.swift, which draws it. */
class FlexAutoMarginHugTest {

    /** Four components of fixtures/properties/layout/flex-margin-auto-shrink.json as converted, without their colors. */
    private val fixture = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"fms_float-001","name":"FMS_Float","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}}]},
        {"id":"box-002","name":"box","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"Float","data":"LEFT"}],"slot":{"parent":"fms_float-001"}},
        {"id":"a-003","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"box-002"}},
        {"id":"b-004","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"}],"slot":{"parent":"box-002"}},
        {"id":"c-005","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"box-002"}},
        {"id":"fms_infloat-011","name":"FMS_InFloat","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}}]},
        {"id":"box-012","name":"box","properties":[{"type":"Float","data":"LEFT"}],"slot":{"parent":"fms_infloat-011"}},
        {"id":"line-013","name":"line","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}}],"slot":{"parent":"box-012"}},
        {"id":"a-014","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"line-013"}},
        {"id":"b-015","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"}],"slot":{"parent":"line-013"}},
        {"id":"c-016","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"line-013"}},
        {"id":"fms_maxwidth-017","name":"FMS_MaxWidth","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}}]},
        {"id":"box-018","name":"box","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}},{"type":"MaxWidth","data":{"type":"length","px":200.0}}],"slot":{"parent":"fms_maxwidth-017"}},
        {"id":"a-019","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"box-018"}},
        {"id":"b-020","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"}],"slot":{"parent":"box-018"}},
        {"id":"c-021","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"box-018"}},
        {"id":"fms_fills-027","name":"FMS_Fills","properties":[{"type":"Width","data":{"type":"length","px":300.0}},{"type":"Height","data":{"type":"length","px":60.0}}]},
        {"id":"box-028","name":"box","properties":[],"slot":{"parent":"fms_fills-027"}},
        {"id":"line-029","name":"line","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":24.0}}],"slot":{"parent":"box-028"}},
        {"id":"a-030","name":"a","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"line-029"}},
        {"id":"b-031","name":"b","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}},{"type":"MarginLeft","data":"auto"}],"slot":{"parent":"line-029"}},
        {"id":"c-032","name":"c","properties":[{"type":"Width","data":{"type":"length","px":50.0}},{"type":"Height","data":{"type":"length","px":20.0}}],"slot":{"parent":"line-029"}}
        ]}
    """.trimIndent()

    /** The composed document: SlotComposer runs the rule. */
    private fun box(name: String, doc: String = fixture): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(doc)).first { it.name == name }.children!!.single()

    private fun width(c: IRComponent) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "Width" }?.data)

    @Test
    fun `a floated flex line, and a line in a float with its block, are as wide as their content`() {
        assertEquals("fit-content", width(box("FMS_Float")))
        val float = box("FMS_InFloat")
        assertEquals("fit-content", width(float))
        assertEquals("fit-content", width(float.children!!.single()))
    }

    @Test
    fun `a line that fills its container, or has no auto margin, keeps its instance`() {
        val fills = box("FMS_Fills")
        assertEquals(null, width(fills))
        assertEquals(null, width(fills.children!!.single()))
        assertEquals(null, width(box("FMS_MaxWidth")))
        val plain = box("FMS_InFloat", fixture.replace("{\"type\":\"MarginLeft\",\"data\":\"auto\"}", "{\"type\":\"MarginLeft\",\"data\":{\"px\":0}}"))
        assertSame(plain, FlexAutoMarginHug.applied(plain))
        // A flex item is sized by its line: `float` does nothing there.
        val item = IRComponent(id = "f", name = "f", children = listOf(box("FMS_Fills")),
            properties = box("FMS_MaxWidth").properties.filter { it.type == "Display" })
        assertSame(item, FlexAutoMarginHug.applied(item))
    }

    @Test
    fun `the block fill stops at the maximum width`() {
        val page = Constraints(minWidth = 0, maxWidth = 300)
        assertEquals(200, BlockFillMaxWidth.cut(page, 200f).maxWidth)
        assertEquals(page, BlockFillMaxWidth.cut(page, 700f))
        assertEquals(page, BlockFillMaxWidth.cut(page, null))
        // A minimum from outside wins, and a negative room is none.
        assertEquals(120, BlockFillMaxWidth.cut(Constraints(minWidth = 120, maxWidth = 300), 50f).maxWidth)
    }

    /** These calls are inside @Composable functions: source pins, this module's idiom. */
    @Test
    fun `the renderer cuts the fill and gives every flex line its auto margins`() {
        val renderer = source("runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
        assertTrue(renderer.contains("BlockFillMaxWidth.modifier(propertyPairs).fillMaxWidth()"))
        for (inner in listOf("horizontal(axes.mainHorizontal,", "vertical(axes.mainVertical,",
            "horizontal(displayConfig.toRowArrangement(),", "vertical(displayConfig.toColumnArrangement(),")) {
            assertTrue(inner, Regex("FlexAutoMargins\\s*\\." + Regex.escape(inner)).containsMatchIn(renderer))
        }
        assertEquals(2, Regex("FlexAutoMargins\\.items\\(").findAll(renderer).count())
    }

    private fun source(path: String): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }
}
