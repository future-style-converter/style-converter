package com.styleconverter.runtime.transforms

// Wave 56 (lane L10, U4) — back faces judged inside the parent's 3D
// rendering context (css-transforms-2 §4.1.2 / §5.1). Property lists are
// verbatim from the converted corpus documents each test names.

import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.core.ir.IRProperty
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackfaceAncestryTest {

    private fun p(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
    private fun rotate(axis: String, deg: Int) =
        p("Transform", """{"type":"functions","list":[{"fn":"rotate$axis","a":{"deg":$deg}}]}""")
    private val hidden = p("BackfaceVisibility", "\"HIDDEN\"")
    private val preserve3d = p("TransformStyle", "\"PRESERVE_3D\"")

    /** The decision the renderer reaches for a child of [parent]. */
    private fun decide(child: List<IRProperty>, vararg ancestors: List<IRProperty>): BackfaceCull.Decision {
        // Outermost first, each publishing for the next — RenderComponent's
        // provider chain.
        val above = ancestors.fold(BackfaceAncestry.NONE) { inherited, own ->
            BackfaceAncestry.published(own, inherited)
        }
        return BackfaceCull.decide(StyleApplier.extractConfig(child.map { it.type to it.data }), above)
    }

    @Test fun `hidden-004 - green turned back by its own 180 is shown, unrotated red is hidden`() {
        val parent = listOf(preserve3d, rotate("X", 180))
        val green = listOf(p("Position", "\"ABSOLUTE\""), hidden, rotate("X", 180))
        val red = listOf(p("Position", "\"ABSOLUTE\""), hidden)
        assertEquals(BackfaceCull.Decision.NONE, decide(green, parent))
        assertEquals(BackfaceCull.Decision.HIDE_SUBTREE, decide(red, parent))
    }

    @Test fun `hidden-001 - a flat rotated grandparent does not take part`() {
        // `perspective; rotateY(45deg)` is FLAT, `.card` starts a context.
        val outer = listOf(p("Perspective", """{"type":"length","px":1000}"""), rotate("Y", 45))
        val card = listOf(preserve3d)
        assertEquals(BackfaceCull.Decision.HIDE_SUBTREE, decide(listOf(rotate("Y", 180), hidden), outer, card))
        assertEquals(BackfaceCull.Decision.NONE, decide(listOf(hidden), outer, card))
    }

    @Test fun `animated-001 - matrix3d parent and child stay visible`() {
        val flip = p(
            "Transform",
            """{"type":"functions","list":[{"fn":"matrix3d","a1":-1,"b1":0,"c1":0,"d1":0,"a2":0,"b2":1,"c2":0,"d2":0,"a3":0,"b3":0,"c3":-1,"d3":0,"a4":0,"b4":0,"c4":0,"d4":1}]}""",
        )
        assertEquals(BackfaceCull.Decision.NONE, decide(listOf(flip, hidden), listOf(flip, preserve3d)))
    }

    @Test fun `a flat element ends the context for its children`() {
        // hidden-004's parent around a flat, untransformed wrapper.
        val parent = listOf(preserve3d, rotate("X", 180))
        assertEquals(BackfaceCull.Decision.NONE, decide(listOf(hidden), parent, emptyList()))
        // …and two nested contexts add up: 180 + 180 faces front.
        assertEquals(BackfaceCull.Decision.NONE, decide(listOf(hidden), parent, parent))
    }

    @Test fun `turned over on both axes faces front`() {
        val parent = listOf(preserve3d, rotate("X", 180))
        assertEquals(BackfaceCull.Decision.NONE, decide(listOf(hidden, rotate("Y", 180)), parent))
    }

    @Test fun `only elements that take part read the channel`() {
        assertTrue(BackfaceAncestry.concerns(listOf(hidden)))
        assertTrue(BackfaceAncestry.concerns(listOf(preserve3d)))
        assertFalse(BackfaceAncestry.concerns(listOf(rotate("X", 180), p("TransformStyle", "\"FLAT\""))))
    }

    @Test fun `the renderer reads, applies and publishes the channel`() {
        // No Robolectric here, so the three seam lines are pinned in source.
        val src = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
            .readText().replace(Regex("\\s+"), " ")
        assertTrue("not read", src.contains("com.styleconverter.runtime.transforms.BackfaceAncestry.Local.current else"))
        assertTrue("not applied", src.contains("lineClampCapPx, backfaceAncestry, perspectiveLink, frame, )"))
        assertTrue("not published", src.contains("BackfaceAncestry.Local provides"))
    }

    // ── U5 — the hidden face as containing block ──

    @Test fun `hidden-003 - the hidden div in a preserve-3d parent contains its absolute child`() {
        // `__1` (preserve-3d) and its child `__1__1` (hidden, nothing else).
        val parent = BackfaceAncestry.published(listOf(preserve3d), BackfaceAncestry.NONE)
        val own = BackfaceAncestry.published(listOf(hidden), parent)
        assertTrue(BackfaceAncestry.hiddenFaceContainsOutOfFlow(listOf(hidden), own))
        // Its blue sibling declares nothing: an ordinary block.
        assertFalse(BackfaceAncestry.hiddenFaceContainsOutOfFlow(emptyList(), own))
    }

    @Test fun `a hidden face outside a preserve-3d parent contains nothing`() {
        // backface-visibility-001: hidden, no 3D parent.
        val own = BackfaceAncestry.published(listOf(hidden), BackfaceAncestry.NONE)
        assertFalse(BackfaceAncestry.hiddenFaceContainsOutOfFlow(listOf(hidden), own))
        // …and only the PARENT counts, not a preserve-3d grandparent.
        val grandparent = BackfaceAncestry.published(listOf(preserve3d), BackfaceAncestry.NONE)
        val flat = BackfaceAncestry.published(emptyList(), grandparent)
        assertFalse(BackfaceAncestry.hiddenFaceContainsOutOfFlow(
            listOf(hidden), BackfaceAncestry.published(listOf(hidden), flat)))
    }

    @Test fun `the renderer asks the hidden-face clause where it picks the container branch`() {
        val src = File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt")
            .readText().replace(Regex("\\s+"), " ")
        assertTrue(src.contains(
            "establishesTransformContainingBlock(component.properties) || " +
                "com.styleconverter.runtime.transforms.BackfaceAncestry.hiddenFaceContainsOutOfFlow( " +
                "component.properties, com.styleconverter.runtime.transforms.BackfaceAncestry.Local.current,"))
    }
}
