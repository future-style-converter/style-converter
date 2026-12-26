package com.styleconverter.runtime.color

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.borders.radius.EdgeBands
import com.styleconverter.runtime.borders.radius.RoundedBox
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 lane L28 (A2.6, A2.10) - where a background stops when it is not the border box.
 * The first test fails when `localEndsAtPaddingBox` returns false. Swift twin (drawn):
 * BackgroundClipBoxTests.
 */
class BackgroundClipBoxTest {

    private fun root(doc: String) = IRDocumentDecoder.decode(doc).components.first().properties.map { it.type to it.data }

    @Test
    fun `a local background of a scroll container ends at the padding edge`() {
        val box = root(LOCAL)
        assertEquals(BackgroundClipInsets(10.dp, 10.dp, 10.dp, 10.dp), ColorExtractor.extractColorConfig(box).backgroundClipInsets)
        // Without a scroll container `local` is `scroll`.
        val visible = box.filterNot { it.first.startsWith("Overflow") }
        assertNull(ColorExtractor.extractColorConfig(visible).backgroundClipInsets)
    }

    @Test
    fun `the clip box has the inner radius`() {
        val box = root(PADDING_BOX)
        val border = RoundedBox.borderBox(Size(80f, 80f),
            BorderRadiusExtractor.extractRadiusConfig(box, null, null), Density(1f), LayoutDirection.Ltr)
        assertEquals(CornerRadius(80f, 80f), border.corners.topLeft)
        val padding = border.inset(EdgeBands(20f, 20f, 20f, 20f))
        assertEquals(CornerRadius(60f, 60f), padding.corners.topLeft)
        // 60px of arc on a 40px side: the arc stays, its own box is wide enough for it.
        assertEquals(false, padding.arcsFit)
        assertEquals(listOf(40f, 60f, 40f, 40f, 40f), padding.parts().map { it.width })
    }

    /** A cut opened in one draw step and closed in a later one also hid this box's border. */
    @Test
    fun `the colour is cut and drawn in one step`() {
        val box = root(PADDING_BOX)
        val chain = ColorApplier.applyColors(Modifier, ColorExtractor.extractColorConfig(box),
            BorderRadiusExtractor.extractRadiusConfig(box, null, null))
        assertEquals(1, chain.foldIn(0) { n, _ -> n + 1 })
    }

    /** Fails when `applyColors` paints a rounded box with its square rectangle fill. */
    @Test
    fun `only a rounded box takes the rounded fill`() {
        val box = root(PADDING_BOX)
        val colors = ColorExtractor.extractColorConfig(box)
        // android.graphics throws in this suite, so look at who made the draw step.
        fun painter(radius: BorderRadiusConfig): String {
            val step = ColorApplier.applyColors(Modifier, colors, radius).foldIn(emptyList<Modifier.Element>()) { l, e -> l + e }.single()
            return step.javaClass.getDeclaredField("onDraw").apply { isAccessible = true }.get(step)!!.javaClass.name
        }
        val rounded = painter(BorderRadiusExtractor.extractRadiusConfig(box, null, null))
        assertTrue(rounded, rounded.contains("BackgroundClipBox"))
        val square = painter(BorderRadiusConfig.NONE)
        assertTrue(square, square.contains("ColorApplier"))
    }

    private companion object {
        /** Two documents of css-backgrounds, verbatim from wave57-final. */
        const val LOCAL = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049","name":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"PaddingTop","data":{"px":40}},{"type":"PaddingRight","data":{"px":40}},{"type":"PaddingBottom","data":{"px":40}},{"type":"PaddingLeft","data":{"px":40}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderLeftWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"DOUBLE"},{"type":"BorderRightStyle","data":"DOUBLE"},{"type":"BorderBottomStyle","data":"DOUBLE"},{"type":"BorderLeftStyle","data":"DOUBLE"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BackgroundAttachment","data":[{"type":"local"}]},{"type":"BackgroundOrigin","data":[{"type":"border-box"}]},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}]},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0-050","name":"background-attachment-local__attachment-local-clipping-color-4__0__0","properties":[{"type":"Height","data":{"type":"length","px":500}}],"slot":{"parent":"wpt__css-backgrounds__background-attachment-local__attachment-local-clipping-color-4__0-049"}},{"id":"background-attachment-local__attachment-local-clipping-color-4__0__0__0-051","name":"background-attachment-local__attachment-local-clipping-color-4__0__0__0","properties":[{"type":"MarginTop","data":{"px":20}}],"slot":{"parent":"background-attachment-local__attachment-local-clipping-color-4__0__0-050"},"text":"Test","meta":{"sourceTag":"p"}}]}"""
        const val PADDING_BOX = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-clip-padding-box-with-border-radius-002__0-139","name":"wpt__css-backgrounds__background-clip-padding-box-with-border-radius-002__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"PaddingTop","data":{"px":20}},{"type":"PaddingRight","data":{"px":20}},{"type":"PaddingBottom","data":{"px":20}},{"type":"PaddingLeft","data":{"px":20}},{"type":"BorderTopWidth","data":{"px":20}},{"type":"BorderRightWidth","data":{"px":20}},{"type":"BorderBottomWidth","data":{"px":20}},{"type":"BorderLeftWidth","data":{"px":20}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderTopLeftRadius","data":{"original":{"v":100,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"px":0}},{"type":"BorderBottomRightRadius","data":{"px":0}},{"type":"BorderBottomLeftRadius","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundClip","data":["PADDING_BOX"]}]}]}"""
    }
}
