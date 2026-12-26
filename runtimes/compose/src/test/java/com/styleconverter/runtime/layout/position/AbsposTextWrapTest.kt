package com.styleconverter.runtime.layout.position

// Wave 57 (lane L3, U2) — JVM pins for AbsposTextWrap on the verbatim wire
// of css-text-decor/text-decoration-inset-005 and -006: an absolute heading
// whose one 32 px sentence is wider than the 358 px canvas.

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.UAHeadingFaceReplay
import com.styleconverter.runtime.typography.UAHeadingFaceWire
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AbsposTextWrapTest {

    // The absolute heading with its <u>, <sup> and <sub> below it.
    private val heading = UAHeadingFaceReplay.site(
        UAHeadingFaceWire.INSET_005, "text-decoration-inset-005__1__0-069").component

    // One declaration in the wire's own spelling.
    private fun prop(type: String, data: String) = IRProperty(type, Json.parseToJsonElement(data))

    // The clamp of the heading with extra declarations of its own.
    private fun spec(vararg extra: IRProperty) =
        AbsposTextWrap.spec(heading.copy(properties = heading.properties + extra), emptyList())

    @Test
    fun `the inset-005 and -006 headings take the clamp`() {
        assertEquals(AbsposTextWrap.Spec(0.dp), spec())
        val six = UAHeadingFaceReplay.site(UAHeadingFaceWire.INSET_006, "text-decoration-inset-006__1__0-076")
        assertEquals(AbsposTextWrap.Spec(0.dp), AbsposTextWrap.spec(six.component, emptyList()))
    }

    @Test
    fun `one declared inset narrows the available width`() {
        assertEquals(20.dp, spec(prop("Left", """{"px":20}"""))!!.insetSum)
        assertEquals(30.dp, spec(prop("Right", """{"px":30}"""))!!.insetSum)
        // A negative inset gives the box more room, not less.
        assertEquals((-10).dp, spec(prop("Right", """{"px":-10}"""))!!.insetSum)
        // Both sides: the box is stretched elsewhere, so no clamp here.
        assertNull(spec(prop("Left", """{"px":20}"""), prop("Right", """{"px":30}""")))
        // A percentage cannot be read from the raw wire: old measure.
        assertNull(spec(prop("Left", """{"percentage":25.0}""")))
    }

    @Test
    fun `the maximum is the slot minus the insets, never below the longest word`() {
        // The 358 px canvas column: wraps at 358.
        assertEquals(358, AbsposTextWrap.maxWidthPx(358, 0, 180))
        assertEquals(328, AbsposTextWrap.maxWidthPx(358, 30, 180))
        // ch-unit-001: a 5ch column one rounding short of its only word.
        assertEquals(45, AbsposTextWrap.maxWidthPx(44, 0, 45))
        // Insets that eat the whole slot leave the longest word.
        assertEquals(45, AbsposTextWrap.maxWidthPx(20, 50, 45))
        // Unbounded slot, or a child that cannot be asked: no clamp.
        assertNull(AbsposTextWrap.maxWidthPx(null, 0, 45))
        assertNull(AbsposTextWrap.maxWidthPx(358, 0, null))
    }

    @Test
    fun `boxes that are not one wrapping sentence keep the unbounded measure`() {
        // A declared width may overflow its containing block.
        assertNull(spec(prop("Width", """{"type":"length","px":600}""")))
        // nowrap and vertical text, declared here or by an ancestor.
        assertNull(spec(prop("WhiteSpace", "\"NOWRAP\"")))
        assertNull(AbsposTextWrap.spec(heading, listOf(prop("WhiteSpace", "\"NOWRAP\""))))
        assertNull(AbsposTextWrap.spec(heading, listOf(prop("WritingMode", "\"VERTICAL_RL\""))))
        // A table child (css-tables/absolute-tables-008…011).
        val table = IRComponent(id = "t", name = "t", properties = listOf(prop("Display", "\"TABLE\"")))
        assertNull(AbsposTextWrap.spec(heading.copy(children = listOf(table)), emptyList()))
        // No text at all.
        assertNull(AbsposTextWrap.spec(heading.copy(_text = null, children = emptyList()), emptyList()))
    }

    @Test
    fun `both nested mounts pass the clamp on`() {
        val renderer = source("core/renderer/ComponentRenderer.kt")
        assertTrue(renderer.contains("endAnchoredMeasure(positionConfig, textWrap)"))
        assertTrue(renderer.contains("absposOverflowMeasure(textWrap = textWrap,"))
        assertTrue(renderer.contains("childConstraints(textWrap, measurable, constraints)"))
        assertTrue(source("layout/position/PositionedAncestorAnchor.kt")
            .contains("childConstraints(textWrap, measurable, constraints)"))
    }

    // The runtime source, found by walking up to the repo root.
    private fun source(rel: String): String {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/$rel"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }
}
