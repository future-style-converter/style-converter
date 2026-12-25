package com.styleconverter.runtime.animations

// Wave 56 (lane L11, U2-android-floor) — only an ANIMATED size is floored at
// web's 50×30 placeholder minimum; the stretched size of an out-of-flow box is
// not. Document: css-flexbox/abspos/flexbox-abspos-child-002 of the opening
// run, verbatim. Reference: four 10×10 squares; Android painted 50×10.
//
// SEEN FAILING without the fix: with the renderer passing `effectiveProperties`
// again, `the renderer asks the animation step` fails; with `axes` answering
// for the stretched list, the old answer (width = true) is what
// `the old question floored the stretched width` records.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.layout.position.AbsposInsetStretch
import java.io.File
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedSizeFloorTest {

    /** ComponentRenderer.kt, found by walking up from the JVM working dir. */
    private val rendererSource: String by lazy {
        val anchor = "runtimes/compose/src/main/java/com/styleconverter/runtime/" +
            "core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, anchor).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "repo root not found" }, anchor).readText()
    }

    /** The composed tree of one document, and a box of it by id prefix. */
    private fun box(json: String, idPrefix: String): IRComponent {
        fun walk(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap { walk(it) }
        return SlotComposer.compose(IRDocumentDecoder.decode(json)).flatMap { walk(it) }
            .first { it.id.startsWith(idPrefix) }
    }

    private val stretchedIds = listOf(8, 9, 10, 11).map { "abspos__flexbox-abspos-child-002__${it}__0-" }
    private fun size(type: String, px: Double) =
        IRProperty(type, buildJsonObject { put("type", "length"); put("px", px) })

    @Test
    fun `a static box has no animated axis`() {
        for (id in stretchedIds) {
            val base = box(CHILD_002, id).properties
            // No keyframes ⇒ the animation step returns the same instance.
            assertFalse(id, AnimatedSizeFloor.axes(base, base, verticalWm = false).any)
        }
    }

    @Test
    fun `the old question floored the stretched width`() {
        for (id in stretchedIds) {
            val c = box(CHILD_002, id)
            // The 10×10 flex container is the containing block.
            val stretched = AbsposInsetStretch.inject(c.properties, ContainingBlock(10f, 10f), c._tag)
            // The stretch appends Width 10; asked of THIS list the answer is
            // "animated width", which is how 10px became 50px.
            assertEquals(id, AnimatedSizeFloor.Axes(width = true, height = false),
                AnimatedSizeFloor.axes(c.properties, stretched, verticalWm = false))
        }
    }

    @Test
    fun `a size supplied by keyframes keeps the floor, a declared one does not`() {
        val none = emptyList<IRProperty>()
        assertEquals(AnimatedSizeFloor.Axes(width = true, height = false),
            AnimatedSizeFloor.axes(none, listOf(size("Width", 40.0)), verticalWm = false))
        assertFalse(AnimatedSizeFloor.axes(listOf(size("Width", 90.0)),
            listOf(size("Width", 40.0)), verticalWm = false).any)
        // Vertical flow: the inline size is the height.
        assertEquals(AnimatedSizeFloor.Axes(width = false, height = true),
            AnimatedSizeFloor.axes(none, listOf(size("InlineSize", 40.0)), verticalWm = true))
    }

    @Test
    fun `the renderer asks the animation step, not the final list`() {
        assertTrue(rendererSource.contains(
            ".axes(transitionedProperties, animatedProperties, verticalWm)"))
        assertFalse(rendererSource.contains("effectiveProperties !== transitionedProperties"))
    }

    private companion object {
        /** wave56-open per-test IR, verbatim. */
        const val CHILD_002 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__0-288","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__0","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__0__0-289","name":"abspos__flexbox-abspos-child-002__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"FlexBasis","data":{"value":{"px":2},"normalizedPixels":2}}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__0-288"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__1-290","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__1","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__1__0-291","name":"abspos__flexbox-abspos-child-002__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"FlexBasis","data":{"value":{"px":100},"normalizedPixels":100}}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__1-290"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__2-292","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__2","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__2__0-293","name":"abspos__flexbox-abspos-child-002__2__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"FlexBasis","data":80}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__2-292"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__3-294","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__3","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__3__0-295","name":"abspos__flexbox-abspos-child-002__3__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"FlexBasis","data":"content"}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__3-294"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__4-296","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__4","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__4__0-297","name":"abspos__flexbox-abspos-child-002__4__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"FlexBasis","data":{"value":{"px":2},"normalizedPixels":2}}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__4-296"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__5-298","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__5","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__5__0-299","name":"abspos__flexbox-abspos-child-002__5__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"FlexBasis","data":{"value":{"px":100},"normalizedPixels":100}}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__5-298"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__6-300","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__6","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__6__0-301","name":"abspos__flexbox-abspos-child-002__6__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"FlexBasis","data":80}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__6-300"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__7-302","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__7","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__7__0-303","name":"abspos__flexbox-abspos-child-002__7__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"FlexBasis","data":"content"}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__7-302"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__8-304","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__8","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__8__0-305","name":"abspos__flexbox-abspos-child-002__8__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Left","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"FlexBasis","data":{"value":{"px":2},"normalizedPixels":2}}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__8-304"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__9-306","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__9","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__9__0-307","name":"abspos__flexbox-abspos-child-002__9__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Left","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"FlexBasis","data":{"value":{"px":100},"normalizedPixels":100}}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__9-306"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__10-308","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__10","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}],"meta":{"role":"ws-after"}},{"id":"abspos__flexbox-abspos-child-002__10__0-309","name":"abspos__flexbox-abspos-child-002__10__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Left","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"FlexBasis","data":80}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__10-308"}},{"id":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__11-310","name":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__11","properties":[{"type":"Display","data":"FLEX"},{"type":"Height","data":{"type":"length","px":10}},{"type":"Width","data":{"type":"length","px":10}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"MarginBottom","data":{"px":5}},{"type":"Position","data":"RELATIVE"}]},{"id":"abspos__flexbox-abspos-child-002__11__0-311","name":"abspos__flexbox-abspos-child-002__11__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"Height","data":{"type":"length","px":10}},{"type":"Left","data":{"px":0}},{"type":"Right","data":{"px":0}},{"type":"FlexBasis","data":"content"}],"slot":{"parent":"wpt__css-flexbox__abspos__flexbox-abspos-child-002__11-310"}}]}"""
    }
}
