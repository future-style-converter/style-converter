package com.styleconverter.runtime.rendering

import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.StyleApplier
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * filter-effects/backdrop-filter-clip-radius-zoom: a 100px box under `zoom: 5`
 * on a 390px page has 78px of divided room, and was measured at it.
 */
class ZoomDeclaredRoomTest {

    private fun prop(type: String, data: String) = type to Json.parseToJsonElement(data)

    @Test
    fun `the declared width of the corpus box is not cut by the divided room`() {
        val config = StyleApplier.extractConfig(listOf(
            prop("Width", """{"type":"length","px":100}"""),
            prop("Height", """{"type":"length","px":20}"""),
            prop("BorderLeftWidth", """{"px":2}"""), prop("BorderRightWidth", """{"px":2}"""),
            prop("BorderLeftStyle", "\"DASHED\""), prop("BorderRightStyle", "\"DASHED\""),
            prop("Zoom", """{"type":"number","value":5}"""),
        ), wptCaptureMode = true)
        val declared = ZoomDeclaredBox.of(config.layout)
        // Content-box under capture: 100 + 2 + 2.
        assertEquals(104f, declared.width!!.value, 0f)
        val room = ZoomApplier.descale(390, 5f)
        assertEquals(104, ZoomApplier.atLeast(room, 104))
        // A box that fits, and an unbounded room, stay as they were.
        assertEquals(room, ZoomApplier.atLeast(room, 40))
        assertEquals(Constraints.Infinity, ZoomApplier.atLeast(Constraints.Infinity, 104))
    }
}
