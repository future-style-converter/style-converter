package com.styleconverter.runtime.effects.backdrop

// Wave 59 (lane L4) — what a backdrop is read from: under a transform, at the
// edge of the page, in a box wider than its parent and below a nested backdrop
// root. The documents are the wave58-final per-test IR of filter-effects/
// backdrop-filter-transform, -image-size-filter-size-mismatch and
// -backdrop-root-clip-path-2, verbatim. Twin: BackdropPlaceTests.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.effects.EffectsFacade
import com.styleconverter.runtime.sizing.PercentWidthOverflow
import com.styleconverter.runtime.sizing.SizingExtractor
import com.styleconverter.runtime.transforms.TransformExtractor
import com.styleconverter.runtime.transforms.TransformFunction
import com.styleconverter.runtime.transforms.TransformMatrixComposer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackdropPlaceTest {

    private fun roots(doc: String) = SlotComposer.compose(IRDocumentDecoder.decode(doc))
    private fun pairs(c: IRComponent) = c.properties.map { it.type to it.data }
    private fun isRoot(c: IRComponent) = BackdropRoot.establishes(pairs(c), EffectsFacade.extractConfig(pairs(c)))

    /** Where the 100 px box of the document stands, turned by 30deg about its middle, at (100, 140). */
    private fun turned(): BackdropMapping {
        val config = TransformExtractor.extractTransformConfig(pairs(roots(TURNED)[1]))
        val plane = TransformMatrixComposer.ctm(config, 1f, 100f, 100f, 50f, 50f).planeHomography()
        return BackdropMapping.translate(100.0, 140.0).after(BackdropMapping(DoubleArray(9) { plane[it].toDouble() }))
    }

    @Test fun `a turned box reads the page under its upright bounds`() {
        val m = turned()
        assertFalse(m.onlyMoves(100.0, 100.0))
        // Half of 100 (cos 30 + sin 30) = 68.30 to every side of the middle (150, 190).
        val b = m.bounds(0.0, 0.0, 100.0, 100.0)!!
        assertEquals(81.70, b[0], 0.01)
        assertEquals(121.70, b[1], 0.01)
        assertEquals(218.30, b[2], 0.01)
        assertEquals(258.30, b[3], 0.01)
        // A turn does not make a blur longer, and there and back is the same point.
        assertEquals(1.0, m.lengthScale(0.0, 0.0, 100.0, 100.0), 1e-6)
        val p = m.map(20.0, 70.0)!!
        val back = m.inverse()!!.map(p[0], p[1])!!
        assertEquals(20.0, back[0], 1e-6)
        assertEquals(70.0, back[1], 1e-6)
    }

    @Test fun `a box that only moves is copied one to one and one seen edge-on shows nothing`() {
        assertTrue(BackdropMapping.translate(7.5, -3.0).onlyMoves(40.0, 20.0))
        val twice = BackdropMapping(doubleArrayOf(2.0, 0.0, 0.0, 0.0, 2.0, 0.0, 0.0, 0.0, 1.0))
        assertFalse(twice.onlyMoves(40.0, 20.0))
        assertEquals(2.0, twice.lengthScale(0.0, 0.0, 40.0, 20.0), 1e-9)
        assertNull(BackdropMapping(doubleArrayOf(0.0, 0.0, 9.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0)).inverse())
        assertNull(BackdropMapping.fromCorners(10.0, 10.0, DoubleArray(8)))
    }

    @Test fun `the corners of a box give its mapping`() {
        val m = turned()
        val q = listOf(0.0 to 0.0, 100.0 to 0.0, 0.0 to 100.0, 100.0 to 100.0).flatMap { m.map(it.first, it.second)!!.toList() }
        val again = BackdropMapping.fromCorners(100.0, 100.0, q.toDoubleArray())!!
        val (a, b) = m.map(30.0, 80.0)!! to again.map(30.0, 80.0)!!
        assertEquals(a[0], b[0], 1e-6)
        assertEquals(a[1], b[1], 1e-6)
    }

    @Test fun `a box of 200 percent pulled back by a quarter stands half before the page`() {
        val box = roots(MISMATCH)[1].children!!.single().children!!.single()
        val sizing = SizingExtractor.extractSizingConfig(pairs(box))
        val factor = PercentWidthOverflow.factor(sizing)
        assertEquals(2f, factor)
        // The percentage counts under a backdrop-filter too; it was held at 0 until wave 59.
        val config = TransformExtractor.extractTransformConfig(pairs(box))
        val own = config.functions.single() as TransformFunction.Translate
        assertEquals(-0.25f, own.xFraction)
        // The transform node is 200 px wide and the box 400: -25% of the box is -50% of the node.
        val seen = PercentWidthOverflow.conjugate(config, factor)
        assertEquals(-0.5f, (seen.functions.single() as TransformFunction.Translate).xFraction)
        assertEquals(1f, seen.originX)
        val slot = BackdropSlot(config, DpOffset.Zero, null, factor)
        assertEquals(400f, slot.paintedWidth(200f, 0f, Density(1f)))
        assertEquals(300f, BackdropSlot(config, DpOffset.Zero, 300.dp).paintedWidth(200f, 0f, Density(1f)))
    }

    @Test fun `the backdrop ends where the page ends and not where the picture does`() {
        // The same box on the capture canvas: 390 px, 16 of them frame at each side.
        val cut = BackdropSampleGeometry.sample(-84, 60, 400, 200, 390, 600, framePx = 16)!!
        assertEquals(BackdropSample(16, 60, 300, 200, 100, 0), cut)
        // To the right the canvas goes on.
        assertEquals(390, BackdropSampleGeometry.sample(300, 60, 400, 200, 390, 600, framePx = 16)!!.let { it.srcLeft + it.width })
        // Without a frame the picture is the page.
        assertEquals(0, BackdropSampleGeometry.sample(-84, 60, 400, 200, 390, 600)!!.srcLeft)
    }

    @Test fun `a clip makes a backdrop root and a plain box does not`() {
        val yellow = roots(CLIPPED).single()
        val magenta = yellow.children!!.single()
        assertFalse(isRoot(yellow))
        assertTrue(isRoot(magenta))
        assertFalse(isRoot(magenta.children!!.single()))
        // `will-change: backdrop-filter` (the wrapper of the other document) makes one as well.
        assertTrue(isRoot(roots(MISMATCH)[1]))
    }

    @Test fun `the picture of a scaled or turned root lies upright in the space of its own box`() {
        fun place(m: BackdropMapping?, w: Double, h: Double, x: Double, y: Double) =
            BackdropRootPlace.of(m, w, h, x, y, 390, 600, 16.0)
        // A root that only stands somewhere is drawn at its place on the canvas, frame included.
        val still = place(BackdropMapping.translate(100.0, 140.0), 100.0, 100.0, 100.0, 140.0)
        assertTrue(still.onPage)
        assertEquals(listOf(100.0, 140.0, 1.0, 390, 600), listOf(still.left, still.top, still.scale, still.width, still.height))
        // Twice as large about its middle (150, 190): the box starts at (50, 90). The page, from the end of
        // the frame at 16, is 187 x 292 px in the space of the box, at the page's own fineness.
        val twice = place(BackdropMapping(doubleArrayOf(2.0, 0.0, 50.0, 0.0, 2.0, 90.0, 0.0, 0.0, 1.0)), 100.0, 100.0, 50.0, 90.0)
        assertFalse(twice.onPage)
        assertEquals(listOf(17.0, 37.0, 2.0, 374, 584), listOf(twice.left, twice.top, twice.scale, twice.width, twice.height))
        // Turned: every point of the page has a place on the picture.
        val m = turned()
        val t = place(m, 100.0, 100.0, 0.0, 0.0)
        assertEquals(1.0, t.scale, 1e-6)
        for ((x, y) in listOf(16.0 to 16.0, 390.0 to 16.0, 16.0 to 600.0, 390.0 to 600.0)) {
            val p = m.inverse()!!.map(x, y)!!
            assertTrue(p[0] + t.left in -1e-6..t.width + 1e-6 && p[1] + t.top in -1e-6..t.height + 1e-6)
        }
        // No area, or seen edge-on: as if it stood on the page.
        assertTrue(place(null, 0.0, 0.0, 5.0, 6.0).onPage)
    }

    /** The modifiers StyleApplier chains for an element while a backdrop document is drawn, outer first. */
    private fun chain(properties: List<Pair<String, JsonElement?>>): List<String> {
        val coordinator = BackdropPassCoordinator.current
        coordinator.beginDocument(declaresBackdropFilter = true)
        try {
            val config = StyleApplier.extractConfig(properties)
            return StyleApplier.applyConfig(
                Modifier, config, isBackdropRoot = BackdropRoot.establishes(properties, config.effects),
            ).foldIn(listOf<String>()) { acc, e -> acc + e.javaClass.simpleName }
        } finally {
            coordinator.reset()
        }
    }

    @Test fun `a root by opacity keeps its picture inside its opacity group`() {
        val magenta = pairs(roots(CLIPPED).single().children!!.single())
        val picture = "DrawWithCacheElement"
        // By its clip-path alone the picture is taken in the step of the effects, outside the background.
        val clipped = chain(magenta)
        assertEquals(1, clipped.count { it == picture })
        assertTrue("$clipped", clipped.indexOf(picture) < clipped.indexOf("BackgroundElement"))
        // With an opacity: once, after the group (a DrawWithContent node) and before the background.
        val faded = chain(magenta + ("Opacity" to Json.parseToJsonElement("""{"alpha":0.8}""")))
        assertEquals("$faded", 1, faded.count { it == picture })
        val at = faded.indexOf(picture)
        assertEquals("$faded", at - 2, faded.indexOf("DrawWithContentElement"))
        assertTrue("$faded", at < faded.indexOf("BackgroundElement"))
    }

    /** An object of an interface that answers [answers] by getter name; only its identity counts. */
    private inline fun <reified T> stub(answers: Map<String, Any?> = emptyMap()): T = java.lang.reflect.Proxy
        .newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ -> answers[method.name] } as T

    @Test fun `a root that was composed again is read from its new slot`() {
        val root = stub<LayoutCoordinates>()
        val element = stub<LayoutCoordinates>(mapOf("getParentLayoutCoordinates" to root))
        val coordinator = BackdropPassCoordinator()
        // The old slot was drawn first; its layer is released with its modifier, so its picture is empty.
        val (old, new) = List(2) { BackdropRootSlot().apply { coordinates = root; plate = stub<ImageBitmap>() } }
        coordinator.register(old)
        coordinator.register(new)
        coordinator.register(new)
        assertTrue(BackdropRoot.above(element, coordinator.roots) === new)
        // The root of another element stays.
        coordinator.register(BackdropRootSlot().apply { coordinates = stub<LayoutCoordinates>() })
        assertEquals(2, coordinator.roots.size)
    }

    private companion object {
        private const val TURNED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-transform__0-216","name":"wpt__filter-effects__backdrop-filter-transform__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":100}},{"type":"Top","data":{"px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"meta":{"role":"ws-after"}},{"id":"wpt__filter-effects__backdrop-filter-transform__1-217","name":"wpt__filter-effects__backdrop-filter-transform__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":100}},{"type":"Top","data":{"px":140}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":30}}]}},{"type":"BorderTopLeftRadius","data":{"px":10}},{"type":"BorderTopRightRadius","data":{"px":10}},{"type":"BorderBottomRightRadius","data":{"px":10}},{"type":"BorderBottomLeftRadius","data":{"px":10}}]}]}"""
        private const val MISMATCH = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__0-137","name":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__0","properties":[],"meta":{"role":"ws-after"}},{"id":"backdrop-filter-image-size-filter-size-mismatch__0__0-138","name":"backdrop-filter-image-size-filter-size-mismatch__0__0","properties":[],"slot":{"parent":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__0-137"},"text":"This test passes if the blue rectangle appears only slightly blurry on both sides, and fails if there if there is any pronounced 'extra' blur or other artifacts on the far side of the filter.","meta":{"sourceTag":"p"}},{"id":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__1-139","name":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__1","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"WillChange","data":[{"type":"property-name","name":"backdrop-filter"}]}]},{"id":"backdrop-filter-image-size-filter-size-mismatch__1__0-140","name":"backdrop-filter-image-size-filter-size-mismatch__1__0","properties":[{"type":"Width","data":{"type":"length","px":200}},{"type":"Height","data":{"type":"length","px":200}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-image-size-filter-size-mismatch__1-139"}},{"id":"backdrop-filter-image-size-filter-size-mismatch__1__0__0-141","name":"backdrop-filter-image-size-filter-size-mismatch__1__0__0","properties":[{"type":"Width","data":{"type":"percentage","value":200}},{"type":"Height","data":{"type":"percentage","value":100}},{"type":"BackdropFilter","data":[{"fn":"blur","r":{"px":10}}]},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translate","x":{"original":{"v":-25,"u":"PERCENT"}},"y":{"px":0}}]}}],"slot":{"parent":"backdrop-filter-image-size-filter-size-mismatch__1__0-140"}}]}"""
        private const val CLIPPED = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003","name":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0","properties":[{"type":"Display","data":"BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}}]},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0-004","name":"backdrop-filter-backdrop-root-clip-path-2__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"ClipPath","data":{"type":"inset","t":{"px":-50},"r":{"px":-50},"b":{"px":-50},"l":{"px":-50}}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":1},"original":{"r":255,"g":0,"b":255}}},{"type":"PaddingTop","data":{"px":100}},{"type":"PaddingRight","data":{"px":100}},{"type":"PaddingBottom","data":{"px":100}},{"type":"PaddingLeft","data":{"px":100}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-backdrop-root-clip-path-2__0-003"}},{"id":"backdrop-filter-backdrop-root-clip-path-2__0__0__0-005","name":"backdrop-filter-backdrop-root-clip-path-2__0__0__0","properties":[{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":-50}},{"type":"Left","data":{"px":-50}},{"type":"Width","data":{"type":"length","px":400}},{"type":"Height","data":{"type":"length","px":400}},{"type":"Display","data":"INLINE"}],"slot":{"parent":"backdrop-filter-backdrop-root-clip-path-2__0__0-004"}}]}"""
    }
}
