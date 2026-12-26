package com.styleconverter.runtime.layout.position

// Wave 58 (lane L44) — `left` of an absolute child counts from the left edge of a
// right-to-left relative container too (css-position-3 §3.1). The placement itself
// is proven by a drawing; pinned here are the boxes it is for and the call.
// Fails with `applies` returning false, and without the call in RenderAbsoluteChild.

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RtlPhysicalLeftTest {

    private val left = PositionConfig(type = PositionType.ABSOLUTE, start = 10.dp, top = 5.dp)

    @Test
    fun `only a physical left on its own under rtl`() {
        assertTrue(RtlPhysicalLeft.applies(left, containerRtl = true))
        assertFalse(RtlPhysicalLeft.applies(left, containerRtl = false))
        assertFalse(RtlPhysicalLeft.applies(left.copy(end = 10.dp), containerRtl = true))
        assertFalse(RtlPhysicalLeft.applies(left.copy(start = null, end = 10.dp), containerRtl = true))
        assertFalse(RtlPhysicalLeft.applies(left.copy(start = null, insetInlineStart = 10.dp), containerRtl = true))
    }

    @Test
    fun `every other box keeps its chain`() {
        assertSame(Modifier, RtlPhysicalLeft.modifier(left, containerRtl = false))
        assertNotEquals(Modifier, RtlPhysicalLeft.modifier(left, containerRtl = true))
    }

    @Test
    fun `the absolute child is mounted through it`() {
        val source = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        assertTrue(source.contains(".then(com.styleconverter.runtime.layout.position.RtlPhysicalLeft.modifier("))
    }
}
