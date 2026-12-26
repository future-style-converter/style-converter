package com.styleconverter.runtime.scrolling

import com.styleconverter.runtime.borders.radius.BorderRadiusApplier
import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.borders.sides.AllBordersConfig
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 lane L28 (A9.5) - a box that clips one axis does not clip its content at its
 * border radius. Fails with `shouldClip` in place of `clipsBothAxes`. Swift twin (drawn):
 * OneAxisRadiusClipTests.
 */
class OneAxisRadiusClipTest {

    @Test
    fun `clip-008 - the circle that clips sideways keeps its square child`() {
        val circle = IRDocumentDecoder.decode(DOC).components.first { it.name == "clip-008__1__0" }
            .properties.map { it.type to it.data }
        val overflow = OverflowExtractor.extractOverflowConfig(circle)
        assertTrue(overflow.shouldClip)
        assertFalse(overflow.clipsBothAxes)
        assertTrue(BorderRadiusApplier.selfPaintsWithoutClip(
            radius = BorderRadiusExtractor.extractRadiusConfig(circle, null, null), sides = AllBordersConfig(),
            overflowClips = overflow.clipsBothAxes, hasBackgroundLayers = false,
            hasClipInsets = false, hasPartialOpacity = false))
    }

    @Test
    fun `both axes keep the rounded clip`() {
        assertTrue(OverflowConfig(overflowX = OverflowBehavior.HIDDEN, overflowY = OverflowBehavior.HIDDEN).clipsBothAxes)
        // hidden + visible computes to hidden + auto (css-overflow-3 §3.1): both clip.
        assertTrue(OverflowConfig(overflowX = OverflowBehavior.HIDDEN).clipsBothAxes)
    }

    @Test
    fun `StyleApplier asks for both axes`() {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/StyleApplier.kt"
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        assertEquals(1, Regex("overflowClips = config\\.overflow\\.clipsBothAxes").findAll(File(dir, path).readText()).count())
    }

    private companion object {
        /** css-overflow/clip-008, verbatim from wave57-final. */
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__clip-008__0-045","name":"wpt__css-overflow__clip-008__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-overflow__clip-008__1-046","name":"wpt__css-overflow__clip-008__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},{"id":"clip-008__1__0-047","name":"clip-008__1__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"OverflowX","data":"CLIP"},{"type":"BackgroundColor","data":{"srgb":{"r":0.9607843137254902,"g":0.8705882352941177,"b":0.7019607843137254},"original":"wheat"}},{"type":"BorderTopLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderTopRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomRightRadius","data":{"original":{"v":50,"u":"PERCENT"}}},{"type":"BorderBottomLeftRadius","data":{"original":{"v":50,"u":"PERCENT"}}}],"slot":{"parent":"wpt__css-overflow__clip-008__1-046"}},{"id":"clip-008__1__0__0-048","name":"clip-008__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"clip-008__1__0-047"}}]}"""
    }
}
