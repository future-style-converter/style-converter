package com.styleconverter.runtime.layout.position

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.color.PageWindow
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.spacing.CollapsedMargin
import com.styleconverter.runtime.spacing.MarginInsets
import com.styleconverter.runtime.spacing.UaBlockEdgeContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Wave 63: what StickyPage hands to StickyShift: the border box out of a node that has its margins in it, the body
 * without the gaps that CSS puts outside of it, a declared height, and the window instead of the page in a fixed box.
 * A window of 300 x 400 px, scrolled by 500, with two px to one css px.
 */
class StickyPageTest {
    private fun Modifier.placed(at: StickyPages.Place) = with(StickyPages) { placed(at) }

    private val head = """{"type":"Position","data":"STICKY"},{"type":"Top","data":{"px":10}}"""
    private fun page(vararg components: String, refuse: () -> Unit = {}): StickyPage {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${components.joinToString()}]}"""))
        val plan = StickyPlan.of(roots, PagePlacement.rewrite(roots), LengthShare.Page(150f, 200f), scrolls = true)!!
        return StickyPage(plan, PageWindow(300f, 400f, ScrollState(500)), density = 2f, refuse).also { it.onSheet.placed(StickyPages.Place(Offset.Zero)) }
    }
    private fun box(id: String, properties: String, parent: String? = null, role: String? = null) =
        """{"id":"$id","name":"$id",${role?.let { "\"meta\":{\"role\":\"$it\"}," } ?: ""}"properties":[$properties]${parent?.let { ",\"slot\":{\"parent\":\"$it\"}" } ?: ""}}"""
    private fun StickyPage.moves(y: Float, height: Int, draws: MarginInsets = MarginInsets.NONE) =
        shift(plan.boxes.getValue("head"), StickyPages.Place(Offset(0f, y)), borderBox(IntSize(300, height), draws))

    @Test
    fun `from its place to the inset below the window's top`() {
        val page = page(box("card", ""), box("head", head, "card"))
        assertEquals("not placed yet", IntOffset.Zero, page.moves(100f, 80))
        page.ground("card").placed(StickyPages.Place(Offset(0f, 100f), IntSize(300, 2000)))
        assertEquals(IntOffset(0, 420), page.moves(100f, 80))
        assertEquals("its margins are in the node", IntOffset(0, 400), page.moves(100f, 80, MarginInsets(0.dp, 10.dp, 0.dp, 0.dp)))
        page.ground("card").placed(StickyPages.Place(Offset(0f, 100f), IntSize(300, 450)))
        assertEquals("held by the end of the card", IntOffset(0, 370), page.moves(100f, 80))
        assertSame("nobody stays in it", Modifier, page.ground("head"))
    }

    /** CSS 2.2 §8.3.1: the margin of the last item leaves its list; the marker rows of the runtime keep it inside. */
    @Test
    fun `it stops where the list ends, not after the margin of the last item`() {
        val page = page(box("card", ""), box("head", head, "card"))
        page.ground("card", CollapsedMargin(0f, 25f)).placed(StickyPages.Place(Offset(0f, 100f), IntSize(300, 500)))
        assertEquals("50 px above the end", IntOffset(0, 370), page.moves(100f, 80))
        fun margins(isItem: Boolean = false, vararg list: String) = ComponentRenderer.marginsLeftInList(SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"l","name":"l","meta":{"sourceTag":"ul"},"properties":[${list.joinToString()}]},""" + listOf("a", "b").joinToString { """{"id":"$it","name":"$it","text":"x","meta":{"sourceTag":"li"},"slot":{"parent":"l"},"properties":[{"type":"MarginTop","data":{"px":7}},{"type":"MarginBottom","data":{"px":25}}]}""" } + """]}""")).single(),
            isItem, UaBlockEdgeContext())
        assertEquals(CollapsedMargin(7f, 25f), margins())
        assertEquals("padding keeps it", CollapsedMargin(7f, 0f), margins(false, """{"type":"PaddingBottom","data":{"px":1}}"""))
        assertEquals("so does a flex item", null, margins(isItem = true))
    }

    @Test
    fun `the body ends before the last gap, unless something is between`() {
        fun held(vararg body: String) = page(box("body", body.joinToString(), role = "body-root"), box("head", head)).run {
            body(first = 30f, last = 50f).placed(StickyPages.Place(Offset.Zero, IntSize(300, 600)))
            moves(0f, 80).y
        }
        assertEquals(600 - 50 - 80, held())
        assertEquals(520, held("""{"type":"PaddingBottom","data":{"px":1}}"""))
        assertEquals("150 css px of its own, from below the first gap", 30 + 300 - 80, held("""{"type":"Height","data":{"type":"length","px":150}}"""))
    }

    /** css-transforms-1 §3: a transform does not change the layout around it. The card is drawn 1000 px further down than it is laid out. */
    @Test
    fun `a transform round it does not count`() {
        val page = page(box("card", """{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateY","y":{"px":500}}]}}"""), box("head", head, "card"))
        val (outside, inside) = page.frame("card")!!
        outside.placed(StickyPages.Place(Offset(0f, 100f), IntSize(300, 2000)))
        inside.placed(StickyPages.Place(Offset(0f, 1100f), IntSize(300, 2000)))
        page.ground("card").placed(StickyPages.Place(Offset(0f, 1100f), IntSize(300, 2000)))
        assertEquals("as without it", IntOffset(0, 420), page.moves(1100f, 80))
        assertEquals("a box with nothing sticky in it is not watched", null, page.frame("head"))
    }

    /** A way through the renderer that has no probe for the transformed box: no number is better than a wrong one. */
    @Test
    fun `a transform nobody tells about is not passed over`() {
        var told = 0
        val page = page(box("card", """{"type":"Transform","data":{"type":"functions","list":[{"fn":"translateY","y":{"px":500}}]}}"""), box("head", head, "card")) { told++ }
        page.ground("card").placed(StickyPages.Place(Offset(0f, 1100f), IntSize(300, 2000)))
        assertEquals(IntOffset.Zero, page.moves(1100f, 80)); assertEquals(IntOffset.Zero, page.moves(1100f, 80))
        assertEquals("said once, not in each frame", 1, told)
    }

    /** `scale(0)` has no inverse: a place in it is no number. */
    @Test
    fun `without a finite place it stays`() {
        val page = page(box("card", ""), box("head", head, "card"))
        page.ground("card").placed(StickyPages.Place(Offset(0f, Float.NaN), IntSize(300, 2000)))
        assertEquals(IntOffset.Zero, page.moves(100f, 80))
    }

    /** `:hover { top: 30px }` on a stuck header: once, as its inset. */
    @Test
    fun `the insets in force count`() {
        val page = page(box("card", ""), box("head", head, "card"))
        page.ground("card").placed(StickyPages.Place(Offset(0f, 100f), IntSize(300, 2000)))
        val box = page.plan.boxes.getValue("head")
        val state = box.insets.with(listOf(com.styleconverter.runtime.core.ir.IRProperty("Top", kotlinx.serialization.json.Json.parseToJsonElement("""{"px":30}"""))))
        assertEquals(IntOffset(0, 460), page.shift(box, StickyPages.Place(Offset(0f, 100f)), Rect(0f, 0f, 300f, 80f), state))
    }

    @Test
    fun `in a fixed box the window counts, however far the page is scrolled`() {
        val page = page(box("bar", """{"type":"Position","data":"FIXED"},{"type":"Top","data":{"px":0}}"""), box("head", head, "bar"))
        page.onLayer.placed(StickyPages.Place(Offset(0f, 7000f)))
        page.ground("bar").placed(StickyPages.Place(Offset(0f, 7000f), IntSize(300, 300)))
        assertEquals(IntOffset(0, 20), page.moves(7000f, 80))
    }
}

/** Boxes that stand somewhere, for the tests of StickyPage and its nodes. */
internal object StickyPages {
    /** A box at [at] on the page; the sheet itself is one at 0. */
    class Place(val at: Offset, override val size: IntSize = IntSize.Zero) : LayoutCoordinates {
        override val providedAlignmentLines get() = emptySet<AlignmentLine>()
        override val parentLayoutCoordinates get() = null
        override val parentCoordinates get() = null
        override val isAttached = true
        override fun windowToLocal(relativeToWindow: Offset) = relativeToWindow - at
        override fun localToWindow(relativeToLocal: Offset) = relativeToLocal + at
        override fun localToRoot(relativeToLocal: Offset) = relativeToLocal + at
        override fun localPositionOf(sourceCoordinates: LayoutCoordinates, relativeToSource: Offset) =
            relativeToSource + (sourceCoordinates as Place).at - at
        override fun localBoundingBoxOf(sourceCoordinates: LayoutCoordinates, clipBounds: Boolean): Rect = error("not asked for")
        override fun get(alignmentLine: AlignmentLine) = AlignmentLine.Unspecified
    }

    fun Modifier.placed(at: Place) = foldIn(Unit) { _, m -> ((m as ModifierNodeElement<*>).create() as LayoutAwareModifierNode).onPlaced(at) }

    /** A `block` with a sticky `label` that has [properties]. */
    fun page(properties: String, window: PageWindow): StickyPage {
        val roots = SlotComposer.compose(IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[
            {"id":"block","name":"block","properties":[]},{"id":"label","name":"label","properties":[$properties],"slot":{"parent":"block"}}]}"""))
        val plan = StickyPlan.of(roots, PagePlacement.rewrite(roots), LengthShare.Page(window.size.width, window.size.height), scrolls = true)!!
        return StickyPage(plan, window, density = 1f).also { it.onSheet.placed(Place(Offset.Zero)) }
    }
}
