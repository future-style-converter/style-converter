package com.styleconverter.runtime.performance

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 58 lane L28 (A15.6) - `contain: paint` cuts the content at the overflow clip edge.
 * Fails when `clipBox` returns null. Swift twin (drawn): PaintContainmentClipTests.
 */
class PaintContainmentClipTest {

    private fun clip(properties: List<IRProperty>, size: Size = Size(100f, 100f)): Rect? {
        val config = StyleApplier.extractConfig(properties.map { it.type to it.data })
        return PaintContainmentClip.clipBox(size, Density(1f), LayoutDirection.Ltr,
            config.performance, config.borders, config.overflow)?.rect
    }

    @Test
    fun `the box of inline-child-with-filter is cut 40px outside its padding edge`() {
        val box = IRDocumentDecoder.decode(DOC).components.first { it.name.endsWith("inline-child-with-filter__1") }
        assertEquals(Rect(-40f, -40f, 140f, 140f), clip(box.properties))
        // Without a margin the clip is the padding edge itself.
        assertEquals(Rect(0f, 0f, 100f, 100f), clip(box.properties.filter { it.type != "OverflowClipMargin" }))
    }

    @Test
    fun `a border is outside the clip edge`() {
        val px = { v: Int -> JsonObject(mapOf("px" to JsonPrimitive(v))) }
        val box = listOf(
            IRProperty("Contain", JsonArray(listOf(JsonPrimitive("CONTENT")))),
            IRProperty("BorderLeftWidth", px(10)), IRProperty("BorderLeftStyle", JsonPrimitive("SOLID")))
        assertEquals(Rect(10f, 0f, 100f, 100f), clip(box))
    }

    @Test
    fun `no paint containment, no clip`() {
        assertNull(clip(listOf(IRProperty("Contain", JsonArray(listOf(JsonPrimitive("SIZE"), JsonPrimitive("LAYOUT")))))))
        assertNull(clip(emptyList()))
    }

    /** Wave 58 (L40). Fails when only paint containment cuts: clip() is null. */
    @Test
    fun `content does not show between the lines of a double border`() {
        val box = CorpusTree.parents("css-backgrounds", "background-attachment-local__attachment-local-clipping-color-6").first()
        assertEquals(Rect(10f, 10f, 290f, 290f), clip(box.properties, Size(300f, 300f)))
        // The border hides it, or nothing is clipped.
        fun with(type: String, word: String) = box.properties.map {
            if (it.type.startsWith(type) && it.type.endsWith(if (type == "Border") "Style" else "")) it.copy(data = JsonPrimitive(word)) else it }
        assertNull(clip(with("Border", "SOLID"), Size(300f, 300f)))
        assertNull(clip(with("Overflow", "VISIBLE"), Size(300f, 300f)))
    }

    private companion object {
        /** css-view-transitions/inline-child-with-filter, verbatim from wave57-final. */
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-view-transitions__inline-child-with-filter__0-317","name":"wpt__css-view-transitions__inline-child-with-filter__0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"role":"body-root"}},{"id":"wpt__css-view-transitions__inline-child-with-filter__1-318","name":"wpt__css-view-transitions__inline-child-with-filter__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":{"r":128,"g":128,"b":128}}},{"type":"OverflowClipMargin","data":{"type":"length","px":40}},{"type":"Contain","data":["PAINT"]},{"type":"ViewTransitionName","data":{"type":"named","name":"target"}},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}]},{"id":"inline-child-with-filter__0__0-319","name":"inline-child-with-filter__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"Left","data":{"px":100}},{"type":"Top","data":{"px":100}},{"type":"Color","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.39215686274509803,"b":0},"original":{"r":0,"g":100,"b":0}}},{"type":"Filter","data":[{"fn":"blur","r":{"px":30}}]},{"type":"Right","data":{"px":-100}},{"type":"Bottom","data":{"px":-100}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5647058823529412,"g":0.9333333333333333,"b":0.5647058823529412},"original":{"r":144,"g":238,"b":144}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"wpt__css-view-transitions__inline-child-with-filter__1-318"},"text":"INLINEBOX","meta":{"sourceTag":"span"}}]}"""
    }
}
