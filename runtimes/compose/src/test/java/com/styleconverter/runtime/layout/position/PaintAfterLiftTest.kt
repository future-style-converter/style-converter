package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Test

/** Wave 58 (lane L1): a later positioned box paints over a lifted one. Twin: SwiftUI PaintAfterLiftTests.swift. */
class PaintAfterLiftTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private val fixedClip = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__filter-effects__backdrop-filter-fixed-clip__0-130","name":"wpt__filter-effects__backdrop-filter-fixed-clip__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":600}},{"type":"Height","data":{"type":"length","px":200}}],"meta":{"role":"ws-after"}},
        {"id":"backdrop-filter-fixed-clip__0__0-131","name":"backdrop-filter-fixed-clip__0__0","properties":[],"slot":{"parent":"wpt__filter-effects__backdrop-filter-fixed-clip__0-130"},"text":"Expected: A green box, overlapping red box, and a small, inset cyan box. The cyan should not extend to the bottom/right edges of the red box.","meta":{"sourceTag":"p","runs":[{"text":"Expected: A green box, overlapping red box, and a small, inset cyan box. The"},{"child":"backdrop-filter-fixed-clip__0__0__0"},{"text":" cyan should not extend to the bottom/right edges of the red box."}]}},
        {"id":"backdrop-filter-fixed-clip__0__0__0-132","name":"backdrop-filter-fixed-clip__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"backdrop-filter-fixed-clip__0__0-131"},"meta":{"sourceTag":"br","role":"line-break"}},
        {"id":"wpt__filter-effects__backdrop-filter-fixed-clip__1-133","name":"wpt__filter-effects__backdrop-filter-fixed-clip__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"Top","data":{"px":110}},{"type":"Left","data":{"px":10}}]},
        {"id":"backdrop-filter-fixed-clip__1__0-134","name":"backdrop-filter-fixed-clip__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-fixed-clip__1-133"}},
        {"id":"backdrop-filter-fixed-clip__1__0__0-135","name":"backdrop-filter-fixed-clip__1__0__0","properties":[{"type":"Position","data":"FIXED"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0,"a":0.5333333333333333},"original":"#f008"}},{"type":"Top","data":{"px":150}},{"type":"Left","data":{"px":50}}],"slot":{"parent":"backdrop-filter-fixed-clip__1__0-134"},"meta":{"role":"ws-after"}},
        {"id":"backdrop-filter-fixed-clip__1__0__1-136","name":"backdrop-filter-fixed-clip__1__0__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1,"a":0.5333333333333333},"original":"#fff8"}},{"type":"Top","data":{"px":90}},{"type":"Left","data":{"px":90}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]}],"slot":{"parent":"backdrop-filter-fixed-clip__1__0-134"}}
        ]}
    """.trimIndent()

    private val edgePixels2 = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__filter-effects__backdrop-filter-edge-pixels-2__0-123","name":"wpt__filter-effects__backdrop-filter-edge-pixels-2__0","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"meta":{"role":"body-root"}},
        {"id":"wpt__filter-effects__backdrop-filter-edge-pixels-2__1-124","name":"wpt__filter-effects__backdrop-filter-edge-pixels-2__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":30}},{"type":"Top","data":{"px":20}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":30}}]}}],"meta":{"role":"ws-after"}},
        {"id":"wpt__filter-effects__backdrop-filter-edge-pixels-2__2-125","name":"wpt__filter-effects__backdrop-filter-edge-pixels-2__2","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":20}}]}]}
        ]}
    """.trimIndent()

    /** The page layer, bottom to top, as the authoring names without the test's prefix. */
    private fun layer(roots: List<IRComponent>) =
        CanvasRootHoist.collectCanvasHoisted(roots).map { it.id.substringAfter("clip__").substringAfter("pixels-2__") }

    @Test
    fun `a box after a lifted sibling gets a layer above it`() {
        val before = roots(fixedClip)
        assertEquals(listOf("1-133", "1__0__0-135"), layer(before))
        val after = PagePlacement.rewrite(before)
        assertEquals(listOf("1-133", "1__0__0-135", "1-133#later"), layer(after))
        // The last layer: the clip and the frames, unpainted, around the filtered box alone.
        val clip = after.last()
        assertEquals(clip.properties.map { it.type }, before[1].properties.map { it.type })
        val green = clip.children!!.single()
        assertEquals(listOf("Position", "Width", "Height"), green.properties.map { it.type })
        assertEquals("backdrop-filter-fixed-clip__1__0__1-136", green.children!!.single().id)
        // The first layer lost both boxes that moved.
        assertEquals(null, after[1].children!!.single().children)
    }

    @Test
    fun `a frame with paint of its own beyond a background is not split`() {
        val filtered = fixedClip.replace("""{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,""",
            """{"type":"Opacity","data":{"alpha":0.5}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,""")
        assertEquals(2, layer(PaintAfterLift.rewrite(roots(filtered))).size)
    }

    @Test
    fun `a later root at the page corner joins the page layer`() {
        val before = roots(edgePixels2)
        assertEquals(listOf("1-124"), layer(before))
        assertEquals(listOf("1-124", "2-125"), layer(PagePlacement.rewrite(before)))
    }

    @Test
    fun `below flow content the static position is not the corner`() {
        val text = edgePixels2.replace(""""meta":{"role":"body-root"}""", """"text":"x","meta":{"role":"body-root"}""")
        assertEquals(listOf("1-124"), layer(PagePlacement.rewrite(roots(text))))
    }
}
