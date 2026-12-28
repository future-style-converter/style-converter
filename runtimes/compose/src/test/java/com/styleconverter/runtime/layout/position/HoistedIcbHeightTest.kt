package com.styleconverter.runtime.layout.position

// Wave 56 (lane L6, U3) — a hoisted box stretches between `top` and `bottom` of
// the initial containing block (css-position-3 §3.5). The canvas height reaches
// it through CanvasRootHoist.hoistedContainingBlock; without that height the
// box collapsed to its content on Android only (iOS and web already stretch).

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HoistedIcbHeightTest {

    // One wire property, parsed from its JSON exactly as the reader sees it.
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    // The body-root geometry of css-position/position-fixed-root-element-flex,
    // copied from the wave56-open per-test IR (colours left out: no geometry).
    private val fixedRoot = listOf(
        prop("Position", "\"FIXED\""),
        prop("Left", """{"px": 10}"""), prop("Right", """{"px": 20}"""),
        prop("Top", """{"px": 30}"""), prop("Bottom", """{"px": 40}"""),
        prop("BorderTopWidth", """{"px": 5}"""), prop("BorderBottomWidth", """{"px": 5}"""),
        prop("BoxSizing", "\"BORDER_BOX\""),
    )

    // What the composed capture root publishes: the 358 px page, no height.
    private val captureRoot = ContainingBlock(widthPx = 358f)

    // The out-of-flow branch's own fallback (RenderComponent): the abspos-only
    // height stands in when the declared channel has none.
    private fun stretched(cb: ContainingBlock) = AbsposInsetStretch.inject(
        fixedRoot, cb.copy(heightPx = cb.heightPx ?: cb.absHeightPx))

    // The injected px of one axis, or null when the axis did not stretch.
    private fun px(props: List<IRProperty>, type: String) =
        props.lastOrNull { it.type == type }?.data?.jsonObject?.get("px")?.jsonPrimitive?.doubleOrNull

    @Test fun `the fixed root is as tall as the page minus its insets`() {
        // 568 − 30 − 40 = 498 and 358 − 10 − 20 = 328: the reference's box.
        val out = stretched(CanvasRootHoist.hoistedContainingBlock(captureRoot, 568f))
        assertEquals(498.0, px(out, "Height")!!, 0.0)
        assertEquals(328.0, px(out, "Width")!!, 0.0)
    }

    @Test fun `a body padding does not narrow the box`() {
        // Wave 60, page example a: the flow is 298 wide, the page 358.
        val flow = captureRoot.copy(widthPx = 298f)
        val out = stretched(CanvasRootHoist.hoistedContainingBlock(flow, 568f, 358f))
        assertEquals(328.0, px(out, "Width")!!, 0.0)
    }

    @Test fun `the height stays off the channel in-flow percentages read`() {
        // CSS 2.2 §10.5: only out-of-flow boxes may resolve against it.
        val cb = CanvasRootHoist.hoistedContainingBlock(captureRoot, 568f)
        assertNull(cb.heightPx)
        assertEquals(568f, cb.absHeightPx!!, 0f)
    }

    @Test fun `a host without canvas geometry changes nothing`() {
        // The defaulted Host parameters: same instance, no stretch.
        assertSame(captureRoot, CanvasRootHoist.hoistedContainingBlock(captureRoot, null))
        assertNull(px(stretched(captureRoot), "Height"))
    }

    // Host is a @Composable, which this module's plain JVM tests cannot run, so
    // its wiring is pinned on the SOURCE (as ChildContainingBlockSeamWiringTest).
    // The slice is Host's overlay loop, comment lines dropped: prose never counts.
    private val overlayCode: String by lazy {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/layout/position/CanvasRootHoist.kt"
        // Climb from the JVM's working directory to the repo root.
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val source = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        // A missing anchor yields "" and fails the pin, never a wider slice.
        source.substringAfter("fun Host(", "").substringAfter("hoisted.forEach { node ->", "")
            .lines().filterNot { it.trim().startsWith("//") }.joinToString(" ") { it.trim() }
    }

    @Test fun `the Host overlay provides that containing block to each hoisted box`() {
        // The one line that delivers the canvas height; without it the tests
        // above stay green while the device draws the box at content height.
        val provides = overlayCode.indexOf("LocalContainingBlock provides " +
            "hoistedContainingBlock(LocalContainingBlock.current, canvasHeight?.value, canvasWidth?.value)")
        assertTrue("Host no longer provides hoistedContainingBlock", provides >= 0)
        // …and it wraps the render call, so the hoisted box really reads it.
        assertTrue("provided after the render call", provides < overlayCode.indexOf(".RenderComponent("))
    }
}
