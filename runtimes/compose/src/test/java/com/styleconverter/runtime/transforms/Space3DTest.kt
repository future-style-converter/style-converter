package com.styleconverter.runtime.transforms

// Wave 59 (lane L4) — the shared 3D space of `transform-style: preserve-3d`
// (css-transforms-2 §4.1.2): one product of matrices, and the nearest box is
// seen. The documents are the wave58-final per-test IR of css-transforms/
// css-transform-3d-transform-style and 3dtransform-and-position-sticky-001,
// verbatim.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class Space3DTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun props(json: String) = roots(
        """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"a","name":"a","properties":$json}]}""",
    ).first().properties

    /** The §6 matrix of a component as a [w]x[h] box about its centre, density 1. */
    private fun matrix(c: IRComponent, w: Float, h: Float) = TransformMatrixComposer.ctm(
        TransformExtractor.extractTransformConfig(c.properties.map { it.type to it.data }), 1f, w, h, w / 2, h / 2,
    )

    @Test
    fun `a card turned with its preserve-3d parent is as wide as the sum of the angles`() {
        val (_, blue) = roots(STYLE_DOC)[1].children!!
        val green = blue.children!!.first()
        val link = ParentPerspective.link(blue.properties, null)
        assertNotNull(link.forChildren!!.space)
        // The parent turns: the child cannot be drawn by its own matrix alone.
        assertTrue(link.forChildren!!.reachesChildren)
        // -60deg then 120deg is 60deg: 400 px become 200, not 400 * 0.5 * 0.5.
        val m = matrix(blue, 400f, 100f) * matrix(green, 400f, 100f)
        assertEquals(100f, m.project(0f, 0f).first, 0.01f)
        assertEquals(300f, m.project(400f, 0f).first, 0.01f)
    }

    @Test
    fun `two cards through each other are cut where they meet`() {
        val (_, blue) = roots(STYLE_DOC)[1].children!!
        val green = blue.children!!.first()
        val mBlue = matrix(blue, 400f, 100f)
        val mGreen = mBlue * matrix(green, 400f, 100f)
        // Blue is nearer on the right half: green leaves out x = 200..400 of its own.
        val cut = PlaneCut.hidden(Plane3D(mBlue, 0.0, 0.0, 400.0, 100.0), mGreen)
        assertEquals(4, cut.size)
        assertEquals(200f, cut.minOf { it.x }, 0.01f)
        assertEquals(400f, cut.maxOf { it.x }, 0.01f)
        assertEquals(0f, cut.minOf { it.y }, 0.01f)
        assertEquals(100f, cut.maxOf { it.y }, 0.01f)
    }

    @Test
    fun `the half that tips away from the camera is hidden by the upright box`() {
        val middle = roots(STICKY_DOC).first().children!!.first()
        val (aqua, olive) = middle.children!!
        val camera = { own: Mat4 -> ParentPerspective.project(own, 300f, 50f, 50f) }
        val mAqua = camera(matrix(aqua, 100f, 100f))
        val mOlive = camera(matrix(olive, 100f, 100f))
        val cut = PlaneCut.hidden(Plane3D(mAqua, 0.0, 0.0, 100.0, 100.0), mOlive)
        // rotateX(30deg) sends the upper half behind: cut at the middle line…
        assertEquals(50f, cut.maxOf { it.y }, 0.01f)
        // …and the upright box covers all of the olive one above it.
        assertTrue(cut.minOf { it.y } < 0f)
        assertTrue(cut.minOf { it.x } < 0.01f && cut.maxOf { it.x } > 99.99f)
        // Turned round, the olive box hides nothing of the upper half.
        val other = PlaneCut.hidden(Plane3D(mOlive, 0.0, 0.0, 100.0, 100.0), mAqua)
        assertEquals(50f, other.minOf { it.y }, 0.01f)
    }

    @Test
    fun `boxes on one plane keep the order of the document`() {
        val card = Plane3D(Mat4.IDENTITY, 0.0, 0.0, 100.0, 100.0)
        assertTrue(PlaneCut.hidden(card, Mat4.IDENTITY).isEmpty())
        // A box 10 px nearer to the viewer hides the whole other one; not the reverse.
        val nearer = Mat4.translate(0f, 0f, 10f)
        assertEquals(4, PlaneCut.hidden(Plane3D(nearer, 0.0, 0.0, 100.0, 100.0), Mat4.IDENTITY).size)
        assertTrue(PlaneCut.hidden(card, nearer).isEmpty())
        // Seen edge-on a box covers nothing.
        val edge = Mat4.rotate3d(1f, 0f, 0f, 90f)
        assertTrue(PlaneCut.hidden(Plane3D(edge, 0.0, 0.0, 100.0, 100.0), Mat4.IDENTITY).isEmpty())
        assertFalse(PlaneCut.facesViewer(Mat4.rotate3d(0f, 1f, 0f, 180f)))
        assertTrue(PlaneCut.facesViewer(Mat4.IDENTITY))
    }

    @Test
    fun `a box drawn again keeps its place in the order`() {
        val space = Space3D()
        val a = Any()
        val b = Any()
        space.note(a, Plane3D(Mat4.IDENTITY, 0.0, 0.0, 1.0, 1.0))
        space.note(b, Plane3D(Mat4.IDENTITY, 0.0, 0.0, 2.0, 2.0))
        space.note(a, Plane3D(Mat4.IDENTITY, 0.0, 0.0, 3.0, 3.0))
        assertTrue(space.before(a).isEmpty())
        assertEquals(3.0, space.before(b).single().right, 0.0)
        space.note(a, null)
        assertTrue(space.before(b).isEmpty())
    }

    @Test
    fun `only an opaque square box hides others and a flattening property ends the space`() {
        val green = """{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5,"b":0},"original":"green"}}"""
        assertTrue(Space3D.isOpaque(props("[$green]")))
        assertFalse(Space3D.isOpaque(props("[]")))
        assertFalse(Space3D.isOpaque(props("""[$green,{"type":"Opacity","data":{"alpha":0.5}}]""")))
        assertFalse(Space3D.isOpaque(props("""[$green,{"type":"BorderTopLeftRadius","data":{"px":9}}]""")))
        val space = """{"type":"TransformStyle","data":"PRESERVE_3D"}"""
        assertTrue(Space3D.preserves3d(props("[$space]")))
        assertFalse(Space3D.preserves3d(props("""[$space,{"type":"OverflowX","data":"HIDDEN"}]""")))
        assertFalse(Space3D.preserves3d(props("""[$space,{"type":"Opacity","data":{"alpha":0.5}}]""")))
        // Two scenes side by side are two spaces; a nested box is in the outer one.
        val outer = ParentPerspective.link(props("[$space]"), null).forChildren!!
        assertNotSame(outer.space, ParentPerspective.link(props("[$space]"), null).forChildren!!.space)
        assertSame(outer.space, ParentPerspective.link(props("[$space]"), outer).forChildren!!.space)
        // Nothing turns and there is no camera: the usual transform routes stay.
        assertFalse(outer.reachesChildren)
        assertNull(ParentPerspective.link(props("[$green]"), outer).forChildren)
    }

    private companion object {
        const val STYLE_DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__css-transform-3d-transform-style__0-147","name":"wpt__css-transforms__css-transform-3d-transform-style__0","properties":[],"text":"Test passes if there is a green square and a blue square, and no any red.","meta":{"sourceTag":"p","role":"ws-after","textStyles":[{"start":26,"end":31,"fontWeight":"bolder"},{"start":45,"end":49,"fontWeight":"bolder"},{"start":69,"end":72,"fontWeight":"bolder"}]}},{"id":"wpt__css-transforms__css-transform-3d-transform-style__1-148","name":"wpt__css-transforms__css-transform-3d-transform-style__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Height","data":{"type":"length","px":100}},{"type":"Top","data":{"px":60}},{"type":"Width","data":{"type":"length","px":400}}]},{"id":"css-transform-3d-transform-style__1__0-149","name":"css-transform-3d-transform-style__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Left","data":{"px":100}},{"type":"Width","data":{"type":"length","px":200}}],"slot":{"parent":"wpt__css-transforms__css-transform-3d-transform-style__1-148"},"meta":{"role":"ws-after"}},{"id":"css-transform-3d-transform-style__1__1-150","name":"css-transform-3d-transform-style__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateY","a":{"deg":-60}}]}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Width","data":{"type":"length","px":400}}],"slot":{"parent":"wpt__css-transforms__css-transform-3d-transform-style__1-148"}},{"id":"css-transform-3d-transform-style__1__1__0-151","name":"css-transform-3d-transform-style__1__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateY","a":{"deg":120}}]}},{"type":"Width","data":{"type":"length","px":400}}],"slot":{"parent":"css-transform-3d-transform-style__1__1-150"}}]}"""
        const val STICKY_DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030","name":"wpt__css-transforms__3dtransform-and-position-sticky-001__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Perspective","data":{"type":"length","px":300}}]},{"id":"3dtransform-and-position-sticky-001__0__0-031","name":"3dtransform-and-position-sticky-001__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Position","data":"RELATIVE"}],"slot":{"parent":"wpt__css-transforms__3dtransform-and-position-sticky-001__0-030"}},{"id":"3dtransform-and-position-sticky-001__0__0__0-032","name":"3dtransform-and-position-sticky-001__0__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":1,"b":1},"original":"aqua"}},{"type":"Position","data":"STICKY"},{"type":"Top","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateZ","z":{"px":0}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"},"meta":{"role":"ws-after"}},{"id":"3dtransform-and-position-sticky-001__0__0__1-033","name":"3dtransform-and-position-sticky-001__0__0__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0},"original":"olive"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Top","data":{"px":0}},{"type":"Left","data":{"px":0}},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateX","a":{"deg":30}}]}}],"slot":{"parent":"3dtransform-and-position-sticky-001__0__0-031"}}]}"""
    }
}
