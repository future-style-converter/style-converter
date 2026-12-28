package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): gradient masks with a place, a size and a box, and layers that are blended.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.styleconverter.runtime.color.BackgroundOriginBox
import com.styleconverter.runtime.color.ColorConfig
import com.styleconverter.runtime.color.FixedBackground
import com.styleconverter.runtime.effects.EffectsFacade
import com.styleconverter.runtime.effects.mask.MaskLayers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleMasksTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private fun pairs(doc: String) = root(doc).properties.map { it.type to it.data }

    /** css-masking-1 §6: a gradient mask is a stack of layers with the sizes, places and boxes of backgrounds. */
    @Test fun aGradientMaskIsALayer() {
        for (doc in listOf(placed, sized, clipped)) assertNotNull(MaskLayers.of(pairs(doc)))
        assertTrue(MaskLayers.of(pairs(sized)) != MaskLayers.of(pairs(sized).filterNot { it.first == "MaskSize" }))
        assertTrue(MaskLayers.of(pairs(clipped)) != MaskLayers.of(pairs(clipped).filterNot { it.first == "MaskClip" }))
        assertTrue(MaskLayers.of(pairs(placed)) != MaskLayers.of(pairs(placed).filterNot { it.first == "MaskPosition" }))
    }

    /** One painter: the older one gets no mask, and the box still counts as masked (filter-effects-2 §2, the backdrop root). */
    @Test fun onlyOnePainterMasks() {
        val effects = EffectsFacade.extractConfig(pairs(placed))
        assertFalse(effects.mask.hasMask)
        assertTrue(effects.masked)
        assertNull(MaskLayers.of(pairs(placed).filterNot { it.first == "MaskImage" }))
    }

    /** css-images-3 §3.2: the stops of a gradient with a size of its own (`circle 45px`) are counted from that size. */
    @Test fun aSizedCircleKeepsItsSize() {
        val config = MaskLayers.of(pairs(circles))!!
        assertTrue(EffectsFacade.extractConfig(pairs(circles)).masked)
        val circle = config.backgroundImages[0] as com.styleconverter.runtime.color.BackgroundImageConfig.RadialGradient
        val stops = com.styleconverter.runtime.color.GradientStopResolver.shaderStops(circle.colorStops, 90f, circle.repeating, circle.interp)!!
        assertEquals(0.49f, stops.second[0], 0.001f)
        assertEquals(0.5f, stops.second[1], 0.001f)
    }

    /** css-backgrounds-3 §2.4: a fixed image is placed in the viewport, and the box shows the part behind it. */
    @Test fun aFixedImageStandsInTheViewport() {
        val sky = root(fixed).children!!.single()
        val boxes = BackgroundOriginBox.extract(sky.properties.map { it.type to it.data })
        assertNotNull(boxes.viewportFor(0))
        assertNull(BackgroundOriginBox.extract(pairs(circles)).viewportFor(0))
        val area = FixedBackground.area(Offset(66f, 616f), Offset(8f, 8f), Size(416f, 1216f), 8f)!!
        assertEquals(Offset(-50f, -600f), area.offset)
        assertEquals(Size(400f, 1200f), area.size)
    }

    private val circles = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-16-with__0__3__0-1692","name":"gallery-16-with__0__3__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.6666666666666666,"g":0.2,"b":0.8},"original":"#a3c"}},{"type":"MaskImage","data":[{"type":"radial-gradient","shape":"circle","pos":{"x":{"px":55},"y":{"px":50}},"stops":[{"color":{"srgb":{"r":0,"g":0,"b":0},"original":"#000"},"position":98,"positionLength":{"px":44.1}},{"color":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"},"position":100,"positionLength":{"px":45}}]},{"type":"radial-gradient","shape":"circle","pos":{"x":{"px":95},"y":{"px":50}},"stops":[{"color":{"srgb":{"r":0,"g":0,"b":0},"original":"#000"},"position":98,"positionLength":{"px":44.1}},{"color":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"},"position":100,"positionLength":{"px":45}}]}]},{"type":"MaskRepeat","data":{"type":"app.irmodels.properties.effects.MaskRepeatValue.NoRepeat"}},{"type":"MaskComposite","data":{"type":"app.irmodels.properties.effects.MaskCompositeValue.Exclude"}}]}]}
"""
    private val placed = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-16-with__0__7__0-1700","name":"gallery-16-with__0__7__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.13333333333333333,"g":0.5333333333333333,"b":0.26666666666666666},"original":"#284"}},{"type":"MaskImage","data":[{"type":"radial-gradient","size":"closest-side","stops":[{"color":{"srgb":{"r":0,"g":0,"b":0},"original":"#000"},"position":95},{"color":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"},"position":100}]}]},{"type":"MaskSize","data":{"width":{"type":"length","px":60},"height":{"type":"length","px":60}}},{"type":"MaskRepeat","data":{"type":"app.irmodels.properties.effects.MaskRepeatValue.NoRepeat"}},{"type":"MaskPosition","data":[{"x":{"type":"right"},"y":{"type":"bottom"}}]}]}]}
"""
    private val sized = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-16-with__0__11__0-1708","name":"gallery-16-with__0__11__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.26666666666666666,"g":0.3333333333333333,"b":0.4666666666666667},"original":"#457"}},{"type":"MaskImage","data":[{"type":"radial-gradient","size":"closest-side","stops":[{"color":{"srgb":{"r":0,"g":0,"b":0},"original":"#000"},"position":95},{"color":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"},"position":100}]}]},{"type":"MaskSize","data":{"width":{"type":"length","px":40},"height":{"type":"length","px":40}}}]}]}
"""
    private val clipped = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-16-with__0__2__0-1690","name":"gallery-16-with__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":70}},{"type":"PaddingTop","data":{"px":18}},{"type":"PaddingRight","data":{"px":18}},{"type":"PaddingBottom","data":{"px":18}},{"type":"PaddingLeft","data":{"px":18}},{"type":"BorderTopWidth","data":{"px":6}},{"type":"BorderRightWidth","data":{"px":6}},{"type":"BorderBottomWidth","data":{"px":6}},{"type":"BorderLeftWidth","data":{"px":6}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.13333333333333333,"g":0.13333333333333333,"b":0.13333333333333333},"original":"#222"}},{"type":"BackgroundColor","data":{"srgb":{"r":0.2,"g":0.4,"b":0.8},"original":"#36c"}},{"type":"MaskImage","data":[{"type":"linear-gradient","stops":[{"color":{"srgb":{"r":0,"g":0,"b":0},"original":"#000"},"position":null},{"color":{"srgb":{"r":0,"g":0,"b":0},"original":"#000"},"position":null}]}]},{"type":"MaskOrigin","data":"BORDER_BOX"},{"type":"MaskClip","data":"CONTENT_BOX"}]}]}
"""
    private val fixed = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-08-with__0__8__0-1177","name":"gallery-08-with__0__8__0","properties":[{"type":"PaddingTop","data":{"px":40}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":50}},{"type":"Width","data":{"type":"length","px":110}},{"type":"Height","data":{"type":"length","px":70}},{"type":"MarginTop","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}]},
{"id":"gallery-08-with__0__8__0__0-1178","name":"gallery-08-with__0__8__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":70}},{"type":"BackgroundImage","data":[{"url":"data:image/png,","data":true}]},{"type":"BackgroundAttachment","data":[{"type":"fixed"}]},{"type":"MarginTop","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"}],"slot":{"parent":"gallery-08-with__0__8__0-1177"}}]}
"""
}
