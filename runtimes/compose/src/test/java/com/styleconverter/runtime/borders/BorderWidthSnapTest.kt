package com.styleconverter.runtime.borders

import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.sides.BorderPixelSnap
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.types.ValueExtractors.LineStyle
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Wave 58 lane L28 (A2.14) - a border is a whole number of pixels (css-backgrounds-3 §3.3).
 * Fails without `snapWidth`. Swift twin: BorderWidthSnapTests.
 */
class BorderWidthSnapTest {

    @Test
    fun `49_75px paints and measures as 49px`() {
        val box = IRDocumentDecoder.decode(DOC).components.first { it.name == "background-clip-padding-box-001__1__0" }
        val sides = BorderSideExtractor.extractBorderConfig(box.properties.map { it.type to it.data })
        assertEquals(49.dp, sides.top.width)
        assertEquals(49.dp, sides.bottom.width)
    }

    @Test
    fun `a hairline keeps one pixel and nothing stays nothing`() {
        fun snap(w: Float) = BorderSideExtractor.snapWidth(BorderSideConfig(width = w.dp, style = LineStyle.SOLID)).width
        assertEquals(listOf(1.dp, 1.dp, 2.dp, 3.dp, 0.dp), listOf(0.2f, 1.9f, 2.5f, 3f, 0f).map(::snap))
    }

    @Test
    fun `on a dense screen the whole pixels are the screen's`() {
        // 0.5px on a 3x screen is one device pixel, 1.5px is four.
        assertEquals(1f / 3, BorderPixelSnap.snap(0.5f, 3f), 1e-6f)
        assertEquals(4f / 3, BorderPixelSnap.snap(1.5f, 3f), 1e-6f)
        assertEquals(1f / 3, BorderPixelSnap.snap(0.1f, 3f), 1e-6f)
        // A width that is whole already stays, at an uneven density too.
        assertEquals(2f, BorderPixelSnap.snap(2f, 3f), 1e-6f)
        assertEquals(2 / 2.625f, BorderPixelSnap.snap(2 / 2.625f, 2.625f), 1e-6f)
    }

    @Test
    fun `the extractor uses the bound scale, and the pages are drawn at one`() {
        try {
            BorderPixelSnap.bind(3f, wptCaptureMode = false)
            val side = BorderSideConfig(width = 0.5.dp, style = LineStyle.SOLID)
            assertEquals(1f / 3, BorderSideExtractor.snapWidth(side).width!!.value, 1e-6f)
            BorderPixelSnap.bind(3f, wptCaptureMode = true)
            assertEquals(1.dp, BorderSideExtractor.snapWidth(side).width)
        } finally {
            BorderPixelSnap.bind(1f, wptCaptureMode = false)
        }
    }

    private companion object {
        /** css-backgrounds/background-clip-padding-box-001, verbatim from wave57-final. */
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-backgrounds__background-clip-padding-box-001__0-136","name":"wpt__css-backgrounds__background-clip-padding-box-001__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-backgrounds__background-clip-padding-box-001__1-137","name":"wpt__css-backgrounds__background-clip-padding-box-001__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"background-clip-padding-box-001__1__0-138","name":"background-clip-padding-box-001__1__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BorderTopWidth","data":{"px":49.75}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BorderBottomWidth","data":{"px":49.75}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"BackgroundClip","data":["PADDING_BOX"]}],"slot":{"parent":"wpt__css-backgrounds__background-clip-padding-box-001__1-137"}}]}"""
    }
}
