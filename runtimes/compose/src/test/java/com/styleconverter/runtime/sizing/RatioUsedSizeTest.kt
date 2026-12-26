package com.styleconverter.runtime.sizing

// Wave 58 (lane L30, U1) — the ratio of a padded box and the automatic minimum
// size. Documents: css-sizing/aspect-ratio of the wave57-final run, the `<p>`
// left out. Reference: a green 100x100 square in all of them; the boxes of
// 004 … 007 stand two together, 50 px high each.
//
// MUST FAIL without the fix: with `inject` returning its input, no box has
// the missing axis.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RatioUsedSizeTest {

    private fun roots(json: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(json))

    private fun used(c: IRComponent) = RatioUsedSize.inject(c.properties, c, wptCaptureMode = true)

    private fun px(p: List<IRProperty>, type: String): Double? =
        (p.lastOrNull { it.type == type }?.let { extractLength(it.data) } as? LengthValue.Exact)?.px

    /** The declared-coordinate sizes of every root of a document. */
    private fun sizes(json: String) = roots(json).map { used(it) }.map { px(it, "Width") to px(it, "Height") }

    @Test
    fun `the ratio works on the box that box-sizing names, an auto ratio on the content box`() {
        assertEquals(listOf(100.0 to 50.0, 100.0 to 50.0), sizes(BORDER_BOX_WIDTH))
        // Content-box sizes: 50 px of padding come on top of the width.
        assertEquals(listOf(50.0 to 50.0, 50.0 to 50.0), sizes(CONTENT_BOX_WIDTH))
        assertEquals(listOf(100.0 to 50.0, 100.0 to 50.0), sizes(BORDER_BOX_HEIGHT))
        assertEquals(listOf(100.0 to 25.0, 100.0 to 25.0), sizes(CONTENT_BOX_HEIGHT))
    }

    @Test
    fun `content larger than the ratio size makes the box grow`() {
        for (json in listOf(TALL_CHILD, VERTICAL_WIDE_CHILD, WIDE_CHILD, ABSOLUTE_TALL_CHILD, ABSOLUTE_WIDE_CHILD)) {
            assertEquals(listOf(100.0 to 100.0), sizes(json))
        }
    }

    @Test
    fun `every other box keeps its list`() {
        // block-aspect-ratio-013: the child is smaller than the ratio size.
        roots(SHORT_CHILD).first().let { assertSame(it.properties, used(it)) }
        val c = roots(TALL_CHILD).first()
        fun same(vararg extra: String) {
            val p = c.properties + extra.map { IRDocumentDecoder.decode(
                """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"x","name":"x","properties":[$it]}]}""")
                .components.first().properties.first() }
            assertSame(p, RatioUsedSize.inject(p, c, true))
        }
        same("""{"type":"MinHeight","data":{"type":"length","px":0}}""")               // the author's minimum
        same("""{"type":"OverflowX","data":"HIDDEN"}""")                                // a box that clips
        same("""{"type":"Height","data":{"type":"length","px":10}}""")                 // both axes known
        same("""{"type":"MaxHeight","data":{"type":"percentage","percentage":50}}""")  // not known here
        assertSame(c.properties, RatioUsedSize.inject(c.properties, c.copy(_text = "x"), true))
        assertSame(c.properties, RatioUsedSize.inject(c.properties, c.copy(_tag = "img"), true))
    }

    @Test
    fun `the arithmetic`() {
        fun r(known: Double, factor: Double, auto: Boolean, border: Boolean, content: Double?, max: Double? = null) =
            RatioUsedSize.missingAxis(known, factor, auto, border, 50.0, 20.0, content, max)
        assertEquals(50.0, r(100.0, 0.5, auto = false, border = true, content = null), 0.0)
        assertEquals(45.0, r(100.0, 0.5, auto = true, border = true, content = null), 0.0)    // (100-50)/2 + 20
        assertEquals(50.0, r(100.0, 0.5, auto = true, border = false, content = null), 0.0)
        assertEquals(80.0, r(100.0, 0.5, auto = false, border = true, content = 60.0), 0.0)   // 60 + 20 of band
        assertEquals(60.0, r(100.0, 0.5, auto = false, border = true, content = 60.0, max = 60.0), 0.0)
        assertEquals(50.0, r(100.0, 0.5, auto = false, border = true, content = 60.0, max = 10.0), 0.0)
    }

    private companion object {
        /** wave57-final per-test IR, verbatim. */
        const val BORDER_BOX_WIDTH = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__1-131","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingLeft","data":{"px":50}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__2-132","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-004__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":1,"h":1},"normalizedRatio":1}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingLeft","data":{"px":50}}]}]}"""
        const val CONTENT_BOX_WIDTH = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__1-134","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}},{"type":"PaddingLeft","data":{"px":50}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__2-135","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-005__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":1,"h":1},"normalizedRatio":1}},{"type":"PaddingLeft","data":{"px":50}}]}]}"""
        const val BORDER_BOX_HEIGHT = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__1-137","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":25}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__2-138","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-006__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":50}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":4,"h":1},"normalizedRatio":4}},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":25}}]}]}"""
        const val CONTENT_BOX_HEIGHT = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__1-140","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":25}},{"type":"AspectRatio","data":{"ratio":{"w":4,"h":1},"normalizedRatio":4}},{"type":"PaddingTop","data":{"px":25}}],"meta":{"role":"ws-after"}},{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__2-141","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-007__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":25}},{"type":"AspectRatio","data":{"ratio":{"auto":true,"w":4,"h":1},"normalizedRatio":4}},{"type":"PaddingTop","data":{"px":25}}]}]}"""
        const val TALL_CHILD = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-009__1-146","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-009__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}}]},{"id":"aspect-ratio__block-aspect-ratio-009__1__0-147","name":"aspect-ratio__block-aspect-ratio-009__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-009__1-146"}}]}"""
        const val VERTICAL_WIDE_CHILD = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-014__1-164","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-014__1","properties":[{"type":"WritingMode","data":"VERTICAL_LR"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":2},"normalizedRatio":0.5}}]},{"id":"aspect-ratio__block-aspect-ratio-014__1__0-165","name":"aspect-ratio__block-aspect-ratio-014__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-014__1-164"}}]}"""
        const val WIDE_CHILD = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-015__1-167","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-015__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":2},"normalizedRatio":0.5}}]},{"id":"aspect-ratio__block-aspect-ratio-015__1__0-168","name":"aspect-ratio__block-aspect-ratio-015__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-015__1-167"}}]}"""
        const val ABSOLUTE_TALL_CHILD = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-012__1-087","name":"wpt__css-sizing__aspect-ratio__abspos-012__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":2,"h":1},"normalizedRatio":2}},{"type":"Position","data":"ABSOLUTE"}]},{"id":"aspect-ratio__abspos-012__1__0-088","name":"aspect-ratio__abspos-012__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-012__1-087"}}]}"""
        const val ABSOLUTE_WIDE_CHILD = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__abspos-013__1-090","name":"wpt__css-sizing__aspect-ratio__abspos-013__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":2},"normalizedRatio":0.5}},{"type":"Position","data":"ABSOLUTE"}]},{"id":"aspect-ratio__abspos-013__1__0-091","name":"aspect-ratio__abspos-013__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__abspos-013__1-090"}}]}"""
        const val SHORT_CHILD = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-013__1-161","name":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-013__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"AspectRatio","data":{"ratio":{"w":1,"h":1},"normalizedRatio":1}}]},{"id":"aspect-ratio__block-aspect-ratio-013__1__0-162","name":"aspect-ratio__block-aspect-ratio-013__1__0","properties":[{"type":"Height","data":{"type":"length","px":50}}],"slot":{"parent":"wpt__css-sizing__aspect-ratio__block-aspect-ratio-013__1-161"}}]}"""
    }
}
