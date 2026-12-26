package com.styleconverter.runtime.borders

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.radius.BorderRadiusApplier
import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.borders.radius.BoxCorners
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.borders.sides.AllBordersConfig
import com.styleconverter.runtime.borders.sides.BorderRingPlan
import com.styleconverter.runtime.borders.sides.BorderSideApplier.Side
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.borders.sides.RingPiece
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.types.ValueExtractors.LineStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 lane L28 (A2.8, A2.9) - borders as rings with mitred corners. Every test here fails
 * when `handles` returns false for its border. Swift twin (which draws the same documents):
 * BorderRingTests.
 */
class BorderRingPlanTest {

    private fun properties(doc: String, name: String) =
        IRDocumentDecoder.decode(doc).components.first { it.name.endsWith(name) }.properties.map { it.type to it.data }

    private fun all(side: BorderSideConfig) = AllBordersConfig(side, side, side, side)

    private fun even(w: Float) = EdgeBands(w, w, w, w)

    @Test
    fun `a double border of 10px is two rings of 3px that follow the radius`() {
        val box = properties(ROUND_DOUBLE, "clipping-color-4__0")
        val sides = BorderSideExtractor.extractBorderConfig(box, wptCaptureMode = true)
        assertTrue(BorderRingPlan.handles(sides, rounded = true))
        val rings = BorderRingPlan.pieces(sides, rounded = true, scale = 1f)
        assertEquals(listOf(even(0f) to even(3f), even(7f) to even(10f)), rings.map { it.outer to it.inner })
        assertTrue(rings.all { it.side == null })
        // Its paint follows the radii, so the box needs no clip that would cut its children.
        assertTrue(BorderRadiusApplier.selfPaintsWithoutClip(
            BorderRadiusExtractor.extractRadiusConfig(box), sides, overflowClips = false,
            hasBackgroundLayers = false, hasClipInsets = false, hasPartialOpacity = false))
    }

    @Test
    fun `an inset border is four trapezoids in two shades`() {
        val sides = BorderSideExtractor.extractBorderConfig(properties(CURRENT_COLOR, "currentcolor__1"), wptCaptureMode = true)
        assertTrue(BorderRingPlan.handles(sides, rounded = false))
        val pieces = BorderRingPlan.pieces(sides, rounded = false, scale = 1f)
        assertEquals(listOf(Side.TOP, Side.END, Side.BOTTOM, Side.START), pieces.map { it.side })
        assertEquals(pieces[0].color, pieces[3].color)
        assertEquals(pieces[1].color, pieces[2].color)
        assertFalse(pieces[0].color == pieces[1].color)
        // The later left and right sides paint over the top's corners, so it stays square there;
        // the left side, last, is cut on both diagonals.
        val box = Size(100f, 40f)
        assertEquals(listOf(Offset(0f, 0f), Offset(100f, 0f), Offset(100f, 5f), Offset(0f, 5f)),
            BorderRingPlan.trapezoid(pieces[0], box))
        assertEquals(listOf(Offset(0f, 0f), Offset(0f, 40f), Offset(5f, 35f), Offset(5f, 5f)),
            BorderRingPlan.trapezoid(pieces[3], box))
    }

    @Test
    fun `a double line is a third of the side in whole pixels`() {
        fun lines(w: Int): List<Float> {
            val rings = BorderRingPlan.pieces(
                all(BorderSideConfig(w.dp, Color.Black, LineStyle.DOUBLE)), rounded = false, scale = 1f)
            return rings.map { it.inner.top - it.outer.top }
        }
        // As Chrome 155 draws them.
        assertEquals(listOf(2f), lines(2))
        assertEquals(listOf(1f, 1f), lines(3))
        assertEquals(listOf(2f, 2f), lines(5))
        assertEquals(listOf(2f, 2f), lines(7))
        assertEquals(listOf(3f, 3f), lines(8))
    }

    @Test
    fun `the odd pixel of a groove`() {
        val groove = all(BorderSideConfig(5.dp, Color.Red, LineStyle.GROOVE))
        fun outerHalf(rounded: Boolean) = BorderRingPlan.pieces(groove, rounded, 1f)
            .filter { it.outer == even(0f) || it.outer == EdgeBands() }.map { it.side to it.inner.top }
        // Square: outside at the top and left; rounded: inside all round (Chrome 155).
        assertEquals(listOf(Side.TOP to 3f, Side.END to 2f, Side.BOTTOM to 2f, Side.START to 3f), outerHalf(false))
        assertEquals(listOf(Side.TOP to 2f, Side.END to 2f, Side.BOTTOM to 2f, Side.START to 2f), outerHalf(true))
    }

    @Test
    fun `a thick side stops where its two corner lines meet`() {
        val widths = EdgeBands(top = 40f, right = 30f, bottom = 0f, left = 30f)
        val top = RingPiece(Color.Red, EdgeBands(), widths, Side.TOP)
        // 60px wide, corner lines of slope 40/30: they meet at (30, 40), the tip of a triangle.
        assertEquals(Offset(30f, 40f), BorderRingPlan.mitre(top, widths, Size(60f, 80f))[2])
    }

    /**
     * background-clip-padding-box-with-border-radius-002: 100px box, 20px border, one 100px
     * radius. The inner edge is an 80px arc on 60px sides; one round rect would be drawn with a
     * 60px arc and leave a white crescent. Fails when `edges` returns `listOf(it.roundRect())`.
     */
    @Test
    fun `the inner edge keeps an arc longer than its side`() {
        val outline = RoundedBox(Rect(0f, 0f, 100f, 100f), BoxCorners(topLeft = CornerRadius(100f)))
        val ring = RingPiece(Color.Black, EdgeBands(), even(20f), null)
        val (outer, inner) = BorderRingPlan.edges(ring, outline, outerIsClipped = false)
        assertEquals(listOf(outline.roundRect()), outer)
        val arc = inner.single { it.topLeftCornerRadius != CornerRadius.Zero }
        assertEquals(CornerRadius(80f), arc.topLeftCornerRadius)
        assertEquals(Rect(20f, 20f, 100f, 100f), Rect(arc.left, arc.top, arc.right, arc.bottom))
        assertTrue(RoundRect(Rect(20f, 20f, 80f, 80f)) in inner)
    }

    @Test
    fun `the strokes keep what they paint right`() {
        val solid = all(BorderSideConfig(2.dp, Color.Red, LineStyle.SOLID))
        assertFalse(BorderRingPlan.handles(solid, rounded = false))
        assertTrue(BorderRingPlan.handles(solid, rounded = true))
        assertFalse(BorderRingPlan.handles(all(BorderSideConfig(2.dp, Color.Red, LineStyle.DASHED)), rounded = true))
        // Two colours meet on a diagonal.
        assertTrue(BorderRingPlan.handles(solid.copy(top = solid.top.copy(color = Color.Blue)), rounded = false))
        assertFalse(BorderRingPlan.handles(AllBordersConfig(), rounded = true))
    }

    private companion object {
        /** css-backgrounds/background-attachment-local/attachment-local-clipping-color-4 and */
        const val ROUND_DOUBLE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049","name":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"PaddingTop","data":{"px":40}},{"type":"PaddingRight","data":{"px":40}},{"type":"PaddingBottom","data":{"px":40}},{"type":"PaddingLeft","data":{"px":40}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"DOUBLE"},{"type":"BorderRightStyle","data":"DOUBLE"},{"type":"BorderBottomStyle","data":"DOUBLE"},{"type":"BorderLeftStyle","data":"DOUBLE"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BackgroundAttachment","data":[{"type":"local"}]},{"type":"BackgroundOrigin","data":[{"type":"border-box"}]},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0-050","name":"background-attachment-local__attachment-local-clipping-color-4__0__0","properties":[{"type":"Height","data":{"type":"length","px":500}}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049"}},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0__0-051","name":"background-attachment-local__attachment-local-clipping-color-4__0__0__0","properties":[{"type":"MarginTop","data":{"px":20}}],"slot":{"parent":"background-attachment-local__attachment-local-clipping-color-4__0__0-050"},"text":"Test","meta":{"sourceTag":"p"}}]}"""
        /** css-color/border-color-currentcolor, both verbatim from wave57-final. */
        const val CURRENT_COLOR = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-color__border-color-currentcolor__0-087","name":"wpt__css-color__border-color-currentcolor__0","properties":[],"text":"Test passes if all the border colors are green","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__1-088","name":"wpt__css-color__border-color-currentcolor__1","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"INSET"},{"type":"BorderRightStyle","data":"INSET"},{"type":"BorderBottomStyle","data":"INSET"},{"type":"BorderLeftStyle","data":"INSET"}],"text":"inset","meta":{"role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__2-089","name":"wpt__css-color__border-color-currentcolor__2","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"OUTSET"},{"type":"BorderRightStyle","data":"OUTSET"},{"type":"BorderBottomStyle","data":"OUTSET"},{"type":"BorderLeftStyle","data":"OUTSET"}],"text":"outset","meta":{"role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__3-090","name":"wpt__css-color__border-color-currentcolor__3","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"RIDGE"},{"type":"BorderRightStyle","data":"RIDGE"},{"type":"BorderBottomStyle","data":"RIDGE"},{"type":"BorderLeftStyle","data":"RIDGE"}],"text":"ridge","meta":{"role":"ws-after"}},{"id":"wpt__css-color__border-color-currentcolor__4-091","name":"wpt__css-color__border-color-currentcolor__4","properties":[{"type":"BorderTopWidth","data":{"px":5}},{"type":"BorderRightWidth","data":{"px":5}},{"type":"BorderBottomWidth","data":{"px":5}},{"type":"BorderLeftWidth","data":{"px":5}},{"type":"BorderTopColor","data":{"original":"currentColor"}},{"type":"BorderRightColor","data":{"original":"currentColor"}},{"type":"BorderBottomColor","data":{"original":"currentColor"}},{"type":"BorderLeftColor","data":{"original":"currentColor"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"MarginBottom","data":{"px":2}},{"type":"BorderTopStyle","data":"GROOVE"},{"type":"BorderRightStyle","data":"GROOVE"},{"type":"BorderBottomStyle","data":"GROOVE"},{"type":"BorderLeftStyle","data":"GROOVE"}],"text":"groove"}]}"""
    }
}
