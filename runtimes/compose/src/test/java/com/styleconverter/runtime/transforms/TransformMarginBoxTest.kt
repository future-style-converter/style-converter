package com.styleconverter.runtime.transforms

// Wave 58 (lane L24, U3) — the origin of a transform counts from the border
// box, not from the box with its margins (css-transforms-1 §4).

import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.CorpusTree.has
import com.styleconverter.runtime.spacing.MarginApplier
import com.styleconverter.runtime.spacing.MarginExtractor
import com.styleconverter.runtime.spacing.MarginInsets
import org.junit.Assert.assertEquals
import org.junit.Test

class TransformMarginBoxTest {

    private fun carrier(section: String, name: String) = CorpusTree.of(section, name)
        .first { it.has("Transform") && it.has("MarginTop") }.properties.map { it.type to it.data }

    // The pivot TransformPivot computes, in px at density 1.
    private fun pivot(origin: Float?, fraction: Float, size: Float, shift: Float) =
        TransformPivot.axisPx(origin, 1f, fraction, size, shift)

    @Test
    fun `a turned box with margins turns around its own middle`() {
        // 300 x 700 with margins of 200 in a parent of 358: the node is 358 wide
        // (cut at the parent) and 1100 high.
        val pairs = carrier("css-backgrounds", "background-attachment-fixed-inside-transform-1")
        val margins = MarginApplier.signedInsets(MarginExtractor.extract(pairs))
        assertEquals(MarginInsets(200.dp, 200.dp, 200.dp, 200.dp), margins)
        val (c, shift) = TransformMarginBox.conjugate(
            TransformExtractor.extractTransformConfig(pairs), DpOffset.Zero, margins, width = 300.dp)
        assertEquals(350f, pivot(c.originXDp?.value, c.originX, 358f, shift.x.value), 0.01f)
        assertEquals(550f, pivot(c.originYDp?.value, c.originY, 1100f, shift.y.value), 0.01f)
    }

    @Test
    fun `a negative top margin of a corpus box does not move the pivot`() {
        // backface-visibility-hidden-005: 100 wide, margin-top -100. The pull is
        // outside the transform node (MarginApplier.applyBlockPull).
        val pairs = carrier("css-transforms", "backface-visibility-hidden-005")
        val margins = MarginApplier.signedInsets(MarginExtractor.extract(pairs))
        val (c, shift) = TransformMarginBox.conjugate(
            TransformExtractor.extractTransformConfig(pairs), DpOffset.Zero, margins, width = 100.dp)
        assertEquals(50f, pivot(c.originYDp?.value, c.originY, 100f, shift.y.value), 0.01f)
    }

    @Test
    fun `an asymmetric margin and a length origin`() {
        val turn = TransformConfig(rotate = 90f, originXDp = 10.dp)
        val (c, shift) = TransformMarginBox.conjugate(
            turn, DpOffset(5.dp, 0.dp), MarginInsets(20.dp, 30.dp, 0.dp, 10.dp), width = null)
        // 5 (position) + 20 (margin) + 10 (origin).
        assertEquals(35f, pivot(c.originXDp?.value, c.originX, 120f, shift.x.value), 0.01f)
        // Box 100 high under a margin of 30: its middle is at 80 of 140.
        assertEquals(80f, pivot(c.originYDp?.value, c.originY, 140f, shift.y.value), 0.01f)
    }

    /** MarginApplier.applyBlockPull applies a negative top or bottom margin outside the transform node. */
    @Test
    fun `a negative block margin does not move the pivot`() {
        // The margins of backface-visibility-hidden-005 again, written out so that
        // the rule is checked without the corpus run; -20 below for the other side.
        // MarginInsets is (left, top, right, bottom).
        val turn = TransformConfig(rotate = 90f)
        val (c, shift) = TransformMarginBox.conjugate(turn, DpOffset.Zero, MarginInsets(0.dp, (-100).dp, 0.dp, (-20).dp), width = null)
        assertEquals(50f, pivot(c.originYDp?.value, c.originY, 100f, shift.y.value), 0.01f)
    }

    @Test
    fun `a pure translation and a box without margins are left alone`() {
        val margins = MarginInsets(20.dp, 20.dp, 20.dp, 20.dp)
        val move = TransformConfig(functions = listOf(TransformFunction.Translate(5.dp, 5.dp, 0.dp)))
        assertEquals(move to DpOffset.Zero, TransformMarginBox.conjugate(move, DpOffset.Zero, margins, 10.dp))
        val turn = TransformConfig(rotate = 90f)
        assertEquals(turn to DpOffset.Zero,
            TransformMarginBox.conjugate(turn, DpOffset.Zero, MarginInsets.NONE, 10.dp))
    }

    /** Wave 61: `translate(50%)` of a box 60 wide with margins of 20 and 10 is 30, not half of the 90 of its node. */
    @Test
    fun `a share of the box does not count the margins`() {
        fun moved(c: TransformConfig, width: Float? = null) =
            TransformMarginBox.conjugate(c, DpOffset.Zero, MarginInsets(20.dp, 6.dp, 10.dp, (-4).dp), width?.dp).first
        val node = 90f to 46f                                                   // 60 x 40 and what the margins pad
        fun TransformFunction.Translate.px() = x.value + xFraction * node.first to y.value + yFraction * node.second
        val listed = TransformConfig(functions = listOf(TransformFunction.Rotate(10f), TransformFunction.Translate(5.dp, 1.dp, 0.dp, 0.5f, -0.5f)))
        for (width in listOf(null, 60f)) {
            val (x, y) = (moved(listed, width).functions[1] as TransformFunction.Translate).px()
            assertEquals(35f, x, 0.01f)
            assertEquals(-19f, y, 0.01f)
            val own = moved(TransformConfig(translateXFraction = 0.5f, translateY = 3.dp, translateYFraction = 0.5f), width)
            assertEquals(30f, own.translateX!!.value + own.translateXFraction!! * node.first, 0.01f)
            assertEquals(23f, own.translateY!!.value + own.translateYFraction!! * node.second, 0.01f)
        }
        val plain = TransformConfig(translateX = 5.dp, functions = listOf(TransformFunction.Translate(5.dp, 1.dp)))
        assertEquals(plain, moved(plain))
    }

    /** Wave 61: `translateX(clamp(10px, 50%, 40px))` counts from the box 60 wide, not from its margins of 20 and 30. */
    @Test
    fun `a clamped share counts from the border box`() {
        fun moved(width: androidx.compose.ui.unit.Dp?, text: String): Float {
            val fn = TransformFunction.Translate(0.dp, 0.dp, xFraction = 1f, xText = text)
            val (c, _) = TransformMarginBox.conjugate(TransformConfig(functions = listOf(fn), translateXFraction = 1f, translateXText = text),
                DpOffset.Zero, MarginInsets(20.dp, 0.dp, 30.dp, 0.dp), width)
            val out = c.functions.single() as TransformFunction.Translate
            val x = TranslatePercent.moved(out.x, out.xFraction, out.xText, 110f, 1f)
            // The longhand goes the same way.
            assertEquals(x, TranslatePercent.moved(c.translateX, c.translateXFraction, c.translateXText, 110f, 1f), 0.01f)
            return x
        }
        for (width in listOf(60.dp, null)) {
            assertEquals(30f, moved(width, "clamp(10px, 50%, 40px)"), 0.01f)
            assertEquals(-30f, moved(width, "max(-50%, -40px)"), 0.01f)
        }
    }
}
