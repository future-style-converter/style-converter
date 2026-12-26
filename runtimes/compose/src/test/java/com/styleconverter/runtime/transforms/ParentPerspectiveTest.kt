package com.styleconverter.runtime.transforms

// Wave 58 (lane L32, U2) — the `perspective` property projects the children
// (css-transforms-2 §8). The documents are the wave57-final per-test IR of
// filter-effects/backdrop-filter-nested-3d-transform-perspective and
// css-transforms/3dtransform-and-position-sticky-001, verbatim.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentPerspectiveTest {

    /** Decode + compose a captured document through the production path; its first root. */
    private fun root(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** The transform config of one component, as StyleApplier extracts it. */
    private fun config(c: IRComponent): TransformConfig =
        TransformExtractor.extractTransformConfig(c.properties.map { it.type to it.data })

    @Test
    fun `the scene gives its perspective to the card and the card to nobody`() {
        val scene = root(CARD_DOC).children!!.first()
        val card = scene.children!!.first()
        // The yellow box above declares none.
        assertNull(ParentPerspective.link(root(CARD_DOC).properties, null).forChildren)
        val sceneLink = ParentPerspective.link(scene.properties, null)
        val own = sceneLink.forChildren
        assertNotNull(own)
        assertEquals(300f, own!!.distancePx, 0f)
        assertEquals(0.5f, own.originXFraction, 0f)
        assertEquals(0.5f, own.originYFraction, 0f)
        // The card is transformed and flat: its children are not projected.
        val cardLink = ParentPerspective.link(card.properties, own)
        assertSame(own, cardLink.fromParent)
        assertNull(cardLink.forChildren)
        assertTrue(ParentPerspective.hasDepth(config(card)))
    }

    @Test
    fun `the card is drawn as the trapezoid of the reference`() {
        val card = root(CARD_DOC).children!!.first().children!!.first()
        // 100x100 card about its centre, density 1.
        val own = TransformMatrixComposer.ctm(config(card), 1f, 100f, 100f, 50f, 50f)
        // Scene 150x140 with 20 px padding: its centre (75, 70) is (55, 50) in the card.
        val m = ParentPerspective.project(own, 300f, 55f, 50f)
        // By hand: rotateY(45deg) sends the left edge to x = 14.64, z = +35.36;
        // w = 1 - 35.36/300 = 0.8821, so X = 55 + (14.64 - 55)/w, Y = 50 + (y - 50)/w.
        val (lx, lt) = m.project(0f, 0f)
        assertEquals(9.25f, lx, 0.05f)
        assertEquals(-6.68f, lt, 0.05f)
        assertEquals(106.68f, m.project(0f, 100f).second, 0.05f)
        // The right edge is behind the plane (z = -35.36): w = 1.1179, shorter.
        val (rx, rt) = m.project(100f, 0f)
        assertEquals(82.16f, rx, 0.05f)
        assertEquals(5.27f, rt, 0.05f)
        // Without the perspective the same card is an upright rectangle.
        assertEquals(0f, own.project(0f, 0f).second, 1e-3f)
    }

    @Test
    fun `an untransformed preserve-3d box hands the perspective on`() {
        val outer = root(STICKY_DOC)
        val middle = outer.children!!.first()
        val own = ParentPerspective.link(outer.properties, null).forChildren
        assertNotNull(own)
        // #middle: preserve-3d, no transform — still the 3D context of #outer,
        // whose camera reaches the children through the product (wave 59).
        val middleLink = ParentPerspective.link(middle.properties, own)
        assertSame(own!!.space, middleLink.forChildren!!.space)
        assertTrue(middleLink.forChildren!!.reachesChildren)
        val (aqua, olive) = middle.children!!
        // translateZ(0) stays on the plane, rotateX(30deg) leaves it.
        assertFalse(ParentPerspective.hasDepth(config(aqua)))
        assertTrue(ParentPerspective.hasDepth(config(olive)))
        // A flat box ends it.
        assertNull(ParentPerspective.link(olive.properties, own).forChildren)
    }

    // ── Corrections after the independent check ──

    /** The properties of one wire list. */
    private fun props(json: String) = root("""{"irVersion":2,"minReaderVersion":2,"components":[{"id":"a","name":"a","properties":$json}]}""").properties

    @Test
    fun `a flat box between ends the perspective`() {
        val own = ParentPerspective.link(props("""[{"type":"Perspective","data":{"type":"length","px":200}}]"""), null).forChildren
        assertNotNull(own)
        // §8: direct children only. A plain 140x140 box between hands nothing on…
        val plain = ParentPerspective.link(props("""[{"type":"Width","data":{"type":"length","px":140}}]"""), own)
        assertSame(own, plain.fromParent)
        assertNull(plain.forChildren)
        // …so the rotateY card below it reads none and takes the usual routes.
        val card = ParentPerspective.link(props("""[{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateY","a":{"deg":45}}]}}]"""), plain.forChildren)
        assertNull(card.fromParent)
        // A transformed preserve-3d box between keeps it (§4.1.2, wave 59).
        val rotated = """[{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":10}}]}}]"""
        assertTrue(ParentPerspective.link(props(rotated), own).forChildren!!.reachesChildren)
    }

    /** `perspective: 200px` with one perspective-origin payload. */
    private fun origin(wire: String): ParentPerspective =
        ParentPerspective.declared(props("""[{"type":"Perspective","data":{"type":"length","px":200}},{"type":"PerspectiveOrigin","data":$wire}]"""))!!

    @Test
    fun `perspective-origin is read from the converter's output`() {
        // The payloads are the converter's output for `left top`, `0px 20px`,
        // `25% 75%`, `top right` and `bottom`, verbatim.
        val keywords = origin("""{"x":{"type":"left"},"y":{"type":"top"}}""")
        assertEquals(0f, keywords.originXFraction, 0f)
        assertEquals(0f, keywords.originYFraction, 0f)
        val lengths = origin("""{"x":{"type":"length","px":0.0},"y":{"type":"length","px":20.0}}""")
        assertEquals(0f, lengths.originXPx!!, 0f)
        assertEquals(20f, lengths.originYPx!!, 0f)
        val percent = origin("""{"x":{"type":"percentage","value":25.0},"y":{"type":"percentage","value":75.0}}""")
        assertEquals(0.25f, percent.originXFraction, 0f)
        assertEquals(0.75f, percent.originYFraction, 0f)
        assertNull(percent.originXPx)
        // A reordered pair names its axes: `right top` written `top right`.
        val reordered = origin("""{"x":{"type":"top"},"y":{"type":"right"}}""")
        assertEquals(1f, reordered.originXFraction, 0f)
        assertEquals(0f, reordered.originYFraction, 0f)
        // A lone vertical keyword stands in both slots: `center bottom`.
        val lone = origin("""{"x":{"type":"bottom"},"y":{"type":"bottom"}}""")
        assertEquals(0.5f, lone.originXFraction, 0f)
        assertEquals(1f, lone.originYFraction, 0f)
    }

    @Test
    fun `an unread perspective-origin component is logged and drawn about the centre`() {
        com.styleconverter.runtime.PropertyTracker.reset()
        val odd = origin("""{"x":{"type":"calc","expr":"1px + 2%"},"y":{"type":"top"}}""")
        assertEquals(0.5f, odd.originXFraction, 0f)
        assertEquals(0f, odd.originYFraction, 0f)
        assertTrue(com.styleconverter.runtime.PropertyTracker.isUnhandled(PerspectiveOriginReader.UNREAD_BREADCRUMB))
    }

    private companion object {
        const val CARD_DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__filter-effects__backdrop-filter-nested-3d-transform-perspective__0-164","name":"wpt__filter-effects__backdrop-filter-nested-3d-transform-perspective__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":150}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":0},"original":"yellow"}}]},{"id":"backdrop-filter-nested-3d-transform-perspective__0__0-165","name":"backdrop-filter-nested-3d-transform-perspective__0__0","properties":[{"type":"Perspective","data":{"type":"length","px":300}},{"type":"PaddingTop","data":{"px":20}},{"type":"PaddingRight","data":{"px":20}},{"type":"PaddingBottom","data":{"px":20}},{"type":"PaddingLeft","data":{"px":20}}],"slot":{"parent":"wpt__filter-effects__backdrop-filter-nested-3d-transform-perspective__0-164"}},{"id":"backdrop-filter-nested-3d-transform-perspective__0__0__0-166","name":"backdrop-filter-nested-3d-transform-perspective__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackdropFilter","data":[{"fn":"invert","v":100}]},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateY","a":{"deg":45}}]}}],"slot":{"parent":"backdrop-filter-nested-3d-transform-perspective__0__0-165"}}]}"""
        const val STICKY_DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030","name":"wpt__css-transforms__3dtransform-and-position-sticky-001__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Perspective","data":{"type":"length","px":300}}]},{"id":"3dtransform-and-position-sticky-001__0__0-031","name":"3dtransform-and-position-sticky-001__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030"}},{"id":"3dtransform-and-position-sticky-001__0__0__0-032","name":"3dtransform-and-position-sticky-001__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"Position","data":"STICKY"},{"type":"Top","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":0}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"},"meta":{"role":"ws-after"}},{"id":"3dtransform-and-position-sticky-001__0__0__1-033","name":"3dtransform-and-position-sticky-001__0__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0},"original":"olive"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateX","a":{"deg":30}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"}}]}"""
    }
}
