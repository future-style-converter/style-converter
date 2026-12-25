package com.styleconverter.test.screenshot

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * wave-56 lane L13 U1 — a `display: none` root has no box (css-display-3
 * §2.5), so it adds NO margin to the composed root stack. Swift twin:
 * DisplayNoneRootStackTests.swift.
 *
 * The four roots are css-view-transitions/fractional-box-new, verbatim from
 * wave56-open: two retired `display: none` boxes with `margin: 15px`, the
 * full-canvas stage, and the retired body-root. The old fold emitted
 * [15, 15, 15] above the stage, which sat 45 px low (android f 0.8658).
 *
 * SEEN RED: with the `generatesNoBox` arm removed from UaBlockMargins.kt both
 * tests fail (gaps [15, 15, 15, 0, 0]; plan (15, 15)).
 */
class DisplayNoneRootStackTest {

    /** The document's four roots, verbatim. */
    private val fractionalBoxNew = """
        {"id":"wpt__css-view-transitions__fractional-box-new__0-210","name":"wpt__css-view-transitions__fractional-box-new__0","properties":[{"type":"Width","data":{"type":"length","px":100.125}},{"type":"Height","data":{"type":"length","px":50.875}},{"type":"ViewTransitionName","data":{"type":"named","name":"one"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":15}},{"type":"MarginRight","data":{"px":15}},{"type":"MarginBottom","data":{"px":15}},{"type":"MarginLeft","data":{"px":15}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"NONE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"meta":{"role":"ws-after"}},
        {"id":"wpt__css-view-transitions__fractional-box-new__1-211","name":"wpt__css-view-transitions__fractional-box-new__1","properties":[{"type":"Width","data":{"type":"length","px":100.125}},{"type":"Height","data":{"type":"length","px":50.875}},{"type":"Position","data":"RELATIVE"},{"type":"Left","data":{"px":0.4}},{"type":"ViewTransitionName","data":{"type":"named","name":"two"}},{"type":"Top","data":{"px":0}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":15}},{"type":"MarginRight","data":{"px":15}},{"type":"MarginBottom","data":{"px":15}},{"type":"MarginLeft","data":{"px":15}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":{"r":0,"g":128,"b":0}}},{"type":"Display","data":"NONE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},
        {"id":"wpt__css-view-transitions__fractional-box-new__2-212","name":"wpt__css-view-transitions__fractional-box-new__2","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Left","data":{"px":0}},{"type":"Top","data":{"px":0}},{"type":"Width","data":{"type":"length","px":358}},{"type":"Height","data":{"type":"length","px":568}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"}]},
        {"id":"wpt__css-view-transitions__fractional-box-new__3-218","name":"wpt__css-view-transitions__fractional-box-new__3","properties":[{"type":"Display","data":"NONE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0.7137254901960784,"b":0.7568627450980392},"original":{"r":255,"g":182,"b":193}}}],"meta":{"role":"body-root"}}
    """.trimIndent()

    /** Decode + slot-compose, the path ComposedCaptureCanvas runs. */
    private fun roots(): List<IRComponent> = SlotComposer.compose(
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[$fractionalBoxNew]}"""))

    @Test
    fun retiredBoxesPushNothing() {
        // Every gap is 0: the stage starts at the canvas content top.
        val plans = roots().map { composedRootStackPlan(it, hostActive = false) }
        assertEquals(listOf(0f, 0f, 0f, 0f, 0f), collapsedRootStackGapsPx(plans))
    }

    @Test
    fun theirPlanIsTransparentSoNeighboursStillCollapse() {
        // (0, 0) and transparent: a margined root on each side keeps ONE
        // max() gap (§8.3.1), exactly as if the element were not there.
        val none = composedRootStackPlan(roots()[0], hostActive = false)
        assertEquals(RootStackMargin(0f, 0f, stripDeclared = true, marginTransparent = true), none)
        val sixteen = RootStackMargin(16f, 16f, stripDeclared = false)
        assertEquals(16f, collapsedRootStackGapsPx(listOf(sixteen, none, sixteen)).subList(1, 3).sum())
    }
}
