package com.styleconverter.runtime.transforms

// Wave 58 (lane L32, U1) — a non-replaced inline box is not transformable
// (css-transforms-1 §2). The document is the wave57-final per-test IR of
// css-transforms/css-transforms-3d-on-anonymous-block-001, verbatim: the
// preserve-3d <div> with its rotateX(90deg) <span> and its <p>.
// Twin: InlineNotTransformableTests.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineNotTransformableTest {

    /** Decode + compose the captured document through the production path; its first root. */
    private fun root(doc: String = DOC): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** The span of the document with one more declaration of its own, as wire JSON. */
    private fun spanWith(type: String, json: String): IRComponent {
        val doc = DOC.replace(SPAN_HEAD, """$SPAN_HEAD{"type":"$type","data":$json},""")
        // The anchor must be in the document, or the variant would be the original.
        assertTrue(doc != DOC)
        return root(doc).children!!.first()
    }

    /** One property from its wire JSON. */
    private fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    /** The types left after the strip, as the renderer calls it. */
    private fun kept(c: IRComponent, extra: List<IRProperty> = emptyList()): List<String> =
        InlineNotTransformable.strip(c, c.properties + extra).map { it.type }

    @Test
    fun `the span loses its transform and keeps the rest`() {
        val span = root().children!!.first()
        assertEquals("span", span._tag)
        assertEquals(listOf("TransformStyle"), kept(span))
        // Without the strip the list still turns the text edge-on.
        assertTrue(TransformExtractor.extractTransformConfig(span.properties.map { it.type to it.data }).hasTransform)
        val stripped = InlineNotTransformable.strip(span, span.properties)
        assertFalse(TransformExtractor.extractTransformConfig(stripped.map { it.type to it.data }).hasTransform)
    }

    @Test
    fun `boxes that are transformable keep the same list`() {
        val div = root()
        val rotate = prop("Transform", """{"type":"functions","list":[{"fn":"rotateX","a":{"deg":90}}]}""")
        // A block box (the <p>, by tag) keeps a transform.
        val p = div.children!!.last()
        assertTrue("Transform" in kept(p, listOf(rotate)))
        // A span with a display that makes a box.
        assertTrue("Transform" in kept(spanWith("Display", "\"INLINE_BLOCK\"")))
        // The same display, but from a state: only the list has it.
        val span = div.children!!.first()
        assertTrue("Transform" in kept(span, listOf(prop("Display", "\"INLINE_BLOCK\""))))
        assertFalse("Transform" in kept(span, listOf(prop("Display", "\"INLINE\""))))
        // Blockified by itself (css-display-3 §2.7).
        assertTrue("Transform" in kept(spanWith("Position", "\"ABSOLUTE\"")))
        assertTrue("Transform" in kept(spanWith("Float", "\"LEFT\"")))
        // Relative positioning does not blockify.
        assertFalse("Transform" in kept(spanWith("Position", "\"RELATIVE\"")))
        // An inline display pinned by the author is inline still.
        assertFalse("Transform" in kept(spanWith("Display", "\"INLINE\"")))
        // No transform at all: the very same instance comes back.
        assertSame(p.properties, InlineNotTransformable.strip(p, p.properties))
    }

    /** The review's row: "Menu" and a turned `<span>` in a `display: [parent]` box. */
    private fun chevron(parent: String, doc: String = ROW): List<String> =
        kept(root(doc.replace("\"FLEX\"", "\"$parent\"")).children!!.last())

    @Test
    fun `a flex or grid item is a block box, so its transform stays`() {
        // Fails without InlineNotTransformable.blockifiedItem.
        for (parent in listOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")) {
            assertTrue(parent, "Transform" in chevron(parent))
        }
        // The author's `inline` is blockified too.
        val declared = ROW.replace("""{"type":"Transform"""", """{"type":"Display","data":"INLINE"},{"type":"Transform"""")
        assertTrue(declared != ROW && "Transform" in chevron("FLEX", declared))
        // In a block box the span is inline.
        assertFalse("Transform" in chevron("BLOCK"))
    }

    @Test
    fun `an item that turns only in a state is a block box as well`() {
        val turn = """{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":180}}]}}"""
        val doc = ROW.replace(""""properties":[$turn]""", """"properties":[],"selectors":[{"condition":"hover","properties":[$turn]}]""")
        assertTrue(doc != ROW)
        val item = root(doc).children!!.last()
        // The renderer hands over the declarations with the matching state's added.
        assertTrue("Transform" in kept(item, item.selectors.single().properties))
        // An item without a transform keeps its instance.
        val menu = root().children!!.last()
        assertSame(menu, InlineNotTransformable.blockifiedItem(menu))
    }

    private companion object {
        const val ROW = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"row","name":"row","properties":[{"type":"Display","data":"FLEX"}],"meta":{"sourceTag":"div"}},{"id":"menu","name":"menu","properties":[],"slot":{"parent":"row"},"text":"Menu","meta":{"sourceTag":"div"}},{"id":"chevron","name":"chevron","properties":[{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotate","a":{"deg":180}}]}}],"slot":{"parent":"row"},"text":"v","meta":{"sourceTag":"span"}}]}"""
        /** Start of the span's property list in [DOC]. */
        const val SPAN_HEAD = """"name":"css-transforms-3d-on-anonymous-block-001__2__0","properties":["""
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2-167","name":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2","properties":[{"type":"TransformStyle","data":"PRESERVE_3D"}]},{"id":"css-transforms-3d-on-anonymous-block-001__2__0-168","name":"css-transforms-3d-on-anonymous-block-001__2__0","properties":[{"type":"TransformStyle","data":"PRESERVE_3D"},{"type":"Transform","data":{"type":"functions","list":[{"fn":"rotateX","a":{"deg":90}}]}}],"slot":{"parent":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2-167"},"text":"Test","meta":{"sourceTag":"span","role":"ws-after"}},{"id":"css-transforms-3d-on-anonymous-block-001__2__1-169","name":"css-transforms-3d-on-anonymous-block-001__2__1","properties":[{"type":"TransformStyle","data":"PRESERVE_3D"}],"slot":{"parent":"wpt__css-transforms__css-transforms-3d-on-anonymous-block-001__2-167"},"text":"Test","meta":{"sourceTag":"p"}}]}"""
    }
}
