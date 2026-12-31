package com.styleconverter.runtime.layout.position

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 62 — what a lifted box keeps of its wrappers, and when it is painted. The rows of LiftedBoxTests.swift. */
class LiftedBoxTest {

    /** One component: [props] as `"Type":data` pairs, [more] as further keys. */
    private fun box(id: String, parent: String?, props: String = "", more: String = "") =
        """{"id":"$id","name":"$id","properties":[""" +
            Regex("""(\w+)=(\{.*?\}|"[^"]*"|\[.*?\])(?:;|$)""").findAll(props).joinToString(",") { """{"type":"${it.groupValues[1]}","data":${it.groupValues[2]}}""" } +
            "]" + (parent?.let { ""","slot":{"parent":"$it"}""" } ?: "") + (if (more.isEmpty()) "" else ",$more") + "}"

    private fun tree(vararg boxes: String): IRComponent = SlotComposer.compose(
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[${boxes.joinToString(",")}]}""")).first()

    private fun child(c: IRComponent, id: String) = c.children!!.first { it.id == id }
    private val card = box("card", null, """Position="RELATIVE"""")
    private val badge = """Position="ABSOLUTE";Right={"px":8};Top={"px":8}"""

    @Test
    fun `the wrappers go along as shells`() {
        val whole = AncestorLift.resolve(tree(card,
            box("body", "card", """FontSize={"px":20};BackgroundColor={"srgb":{"r":1,"g":0,"b":0}}""",
                """"meta":{"sourceTag":"h3"},"media":[{"query":"(max-width: 500px)","properties":[{"type":"Display","data":"NONE"}]}]"""),
            box("plain", "body", """BackgroundColor={"srgb":{"r":1,"g":0,"b":0}}"""),
            box("badge", "plain", badge)))
        val lifted = child(whole, "badge")
        // The containing block reads the merged list; the box itself keeps its own.
        assertTrue(lifted.properties.any { it.type == "FontSize" })
        assertEquals(listOf("Position", "Right", "Top"), lifted.handedDown!!.own.map { it.type })
        // Only the wrapper with something to say, without its paint.
        val shell = lifted.handedDown!!.around(lifted)
        assertTrue(HandedDown.isShell(shell))
        assertEquals("h3" to listOf("FontSize"), shell._tag to shell.properties.map { it.type })
        assertTrue(HandedDown.isGone(shell.media.single().properties))
        val inner = shell.children!!.single()
        assertEquals("badge", inner.id)
        assertNull(inner.handedDown)
        assertEquals(3, inner.properties.size)
    }

    @Test
    fun `a wrapper that hands nothing down leaves no shell`() {
        val whole = AncestorLift.resolve(tree(card, box("body", "card", """Display="FLEX""""), box("badge", "body", badge)))
        assertNull(child(whole, "badge").handedDown)
    }

    @Test
    fun `the layer places the box, and its shells do not bring the insets back`() {
        val whole = AncestorLift.resolve(tree(card, box("body", "card", """FontSize={"px":20}"""), box("badge", "body", badge)))
        val mount = AbsoluteLayer.split(whole)!!.above.single()
        assertEquals(listOf("Position"), mount.child.handedDown!!.own.map { it.type })
    }

    @Test
    fun `nothing leaves the level of a wrapper that is a stacking context`() {
        fun lifted(wrapper: String, z: Int, host: String = card) = tree(host, box("body", "card", wrapper), box("badge", "body", """$badge;ZIndex={"value":$z}"""))
            .let { t -> AncestorLift.resolve(t).takeIf { it !== t }?.let { ItemPlacementExtractor.zIndex(child(it, "badge").properties) ?: 0 } }
        assertEquals(5, lifted("", 5))
        assertEquals(0, lifted("""Isolation="ISOLATE"""", 5))
        assertEquals(3, lifted("""ZIndex={"value":3}""", 5, box("card", null, """Position="RELATIVE";Display="FLEX"""")))
        // Behind the words but above the ground of the wrapper: it stays.
        assertNull(lifted("""Isolation="ISOLATE"""", -1))
    }

    @Test
    fun `these hold a box at any depth`() {
        // A wrapper drawn as one group; a title over all columns, whose containing block is the multicol box.
        for (wrapper in listOf("""MixBlendMode="MULTIPLY"""", """ColumnSpan="ALL"""")) {
            val t = tree(card, box("body", "card", wrapper), box("plain", "body"), box("badge", "plain", badge))
            assertSame(wrapper, t, AncestorLift.resolve(t))
        }
    }

    @Test
    fun `the share of the box before its static place`() {
        fun share(wrapper: String, own: String = ""): Pair<Float, Float> {
            val t = tree(box("w", null, wrapper), box("b", "w", own))
            return StaticShare.of(t.children!!.single(), t, emptyList()).let { it.x to it.y }
        }
        assertEquals(0f to 0f, share(""))
        assertEquals(1f to 0f, share("""Direction="RTL""""))
        assertEquals(.5f to 1f, share("""Display="FLEX";JustifyContent="CENTER";AlignItems="FLEX_END""""))
        assertEquals(0f to .5f, share("""Display="FLEX";JustifyContent="SPACE_BETWEEN";AlignItems="FLEX_END"""", """AlignSelf="CENTER""""))
        assertEquals(.5f to 1f, share("""Display="FLEX";FlexDirection="COLUMN_REVERSE";AlignItems="CENTER""""))
        assertEquals(1f to .5f, share("""Display="GRID";JustifyItems="END";AlignItems="CENTER""""))
    }

    @Test
    fun `a positioned box after the shade is painted after it, one before it is not`() {
        val whole = AncestorLift.resolve(tree(card,
            box("media", "card"), box("early", "media", """Position="RELATIVE""""),
            box("shade", "media", """Position="ABSOLUTE";Top={"px":0};Left={"px":0}"""),
            box("late", "media", """Position="RELATIVE""""), box("words", "card"),
            box("clip", "card", """OverflowX="HIDDEN""""), box("cut", "clip", """Position="RELATIVE""""),
            box("top", "card", """Position="RELATIVE";ZIndex={"value":2}"""), box("last", "card", """Position="RELATIVE"""")))
        // Read before the shade left `media`: it stands after `media` now, but `late` still comes later.
        val split = AbsoluteLayer.split(whole)!!
        assertEquals(listOf("late", "last", "top"), split.later)
        assertEquals(listOf(0f, 1f, 3f), listOf("shade", "late", "top").map { split.turn(it, 9f) })
        assertEquals(split.later.toSet(), split.recordings!!.ids)
    }

    @Test
    fun `without such a box the layer stays as it was`() {
        val split = AbsoluteLayer.split(AncestorLift.resolve(tree(card, box("media", "card"), box("badge", "media", badge), box("words", "card"))))!!
        assertNull(split.recordings)
        assertEquals(7f, split.turn("badge", 7f))
    }

    // ── what holds right now (PlacedInForce) ──

    private val phone = """"media":[{"query":"(max-width: 600px)","properties":[%s]}]"""
    private val static = phone.format("""{"type":"Position","data":"STATIC"}""")
    private val relative = phone.format("""{"type":"Position","data":"RELATIVE"}""")
    private val narrow = PlacedInForce { it == "(max-width: 600px)" }

    @Test
    fun `a media block that holds decides which box contains it`() {
        // Static on a phone: it stays in its wrapper. Without the block in force it leaves.
        val t = tree(card, box("body", "card"), box("badge", "body", badge, static))
        assertNull(AncestorLift.resolve(t, narrow).children!!.firstOrNull { it.id == "badge" })
        assertEquals("badge", child(AncestorLift.resolve(t), "badge").id)
        // The wrapper becomes the containing block, or the card does.
        assertNull(AncestorLift.resolve(tree(card, box("body", "card", more = relative), box("badge", "body", badge)), narrow)
            .children!!.firstOrNull { it.id == "badge" })
        assertEquals("badge", child(AncestorLift.resolve(tree(box("card", null, more = relative), box("body", "card"), box("badge", "body", badge)), narrow), "badge").id)
    }

    @Test
    fun `the insets of a block that holds are the ones the layer counts with, and once is enough`() {
        val inset = phone.format("""{"type":"Top","data":{"px":40}}""")
        val whole = AncestorLift.resolve(tree(card, box("badge", "card", badge, inset)), narrow)
        assertEquals(listOf("Position", "Right", "Top"), child(whole, "badge").properties.map { it.type })
        assertTrue(child(whole, "badge").properties.last().data.toString().contains("40"))
        assertSame(whole, AncestorLift.resolve(whole, narrow))
    }

    private fun stops(type: String, data: String) = tree(box("x", null, "$type=$data")).properties
        .let { listOf(com.styleconverter.runtime.core.ir.IRKeyframeStop(0.0, it)) }
    private val runs = """AnimationName=[{"type":"identifier","name":"in"}]"""
    private val fading = PlacedInForce(mapOf("in" to stops("Opacity", """{"alpha":0}""")))

    @Test
    fun `a box fades with its wrapper`() {
        val whole = AncestorLift.resolve(tree(card, box("body", "card", """Opacity={"alpha":0};$runs"""), box("badge", "body", badge)), fading)
        assertTrue(child(whole, "badge").properties.any { it.type == "AnimationName" })
        // It can run one animation only: with one of its own it stays where the wrapper fades it.
        assertNull(AncestorLift.resolve(tree(card, box("body", "card", runs), box("badge", "body", "$badge;$runs")), fading)
            .children!!.firstOrNull { it.id == "badge" })
    }

    @Test
    fun `a box in a cell stays there when the row contains it`() {
        val t = tree(box("card", null, """Position="RELATIVE";Display="TABLE_ROW""""), box("body", "card"), box("badge", "body", badge))
        assertSame(t, AncestorLift.resolve(t))
        val cell = tree(box("card", null, """Position="RELATIVE";Display="TABLE_CELL""""), box("body", "card"), box("badge", "body", badge))
        assertEquals("badge", child(AncestorLift.resolve(cell), "badge").id)
    }

    @Test
    fun `a box without a top stands below the block before it and its margin`() {
        val menu = box("menu", "card", """Position="ABSOLUTE";Left={"px":0}""")
        val t = tree(card, box("button", "card", """Height={"type":"length","px":20};MarginBottom={"px":6}"""), menu)
        val whole = AncestorLift.resolve(t)
        assertEquals(listOf("button", "menu" + AncestorLift.PLACE, "menu"), whole.children!!.map { it.id })
        val mount = AbsoluteLayer.split(whole)!!
        assertEquals(listOf("menu"), mount.above.map { it.child.id })
        // Read again it is done, also when its tag is a block (this never ended).
        assertSame(whole, AncestorLift.resolve(whole))
        // The marker takes no part in the margins, but it knows the one above it.
        val plan = com.styleconverter.runtime.core.renderer.ComponentRenderer.blockCollapsePlanFor(mount.flow, true,
            com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(mount.flow, 0)).plan!!
        assertEquals(6f, plan.override(1)!!.topPx)
        // In a box with a closed edge the block holds that margin itself, and the marker comes after it.
        val closed = AncestorLift.resolve(t.copy(properties = t.properties + tree(box("x", null, """PaddingBottom={"px":1}""")).properties))
        val inside = com.styleconverter.runtime.core.renderer.ComponentRenderer.blockCollapsePlanFor(AbsoluteLayer.split(closed)!!.flow, true,
            com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(closed, 0)).plan!!
        assertEquals(listOf(6f, 0f), listOf(inside.override(0)!!.bottomPx, inside.override(1)!!.topPx))
        // Only the layer can place it.
        assertSame(t, AncestorLift.resolve(t, layered = false))
        // Below a button too, whose line a block ends; an inline box would stand beside it.
        val inline = box("button", "card", """Display="INLINE_BLOCK"""")
        assertEquals(listOf("button", "menu" + AncestorLift.PLACE, "menu"), AncestorLift.resolve(tree(card, inline, menu)).children!!.map { it.id })
        val words = tree(card, inline, box("menu", "card", """Position="ABSOLUTE";Left={"px":0};Display="INLINE_BLOCK""""))
        assertSame(words, AncestorLift.resolve(words))
        // Without any inset it asks for both axes.
        val loose = AncestorLift.resolve(tree(card, inline, box("menu", "card", """Position="ABSOLUTE""""))).children!!.last().staticPlace!!
        assertEquals(true to true, loose.x to loose.y)
    }

    @Test
    fun `only a box in the flow lets the margins of its children out`() {
        fun host(position: String) = tree(box("card", null, "Position=\"$position\""), box("body", "card", """MarginTop={"px":10};Height={"type":"length","px":20}"""), box("badge", "card", badge))
        assertEquals(listOf(false, true, true), listOf("RELATIVE", "ABSOLUTE", "FIXED").map { AbsoluteLayer.keepsMargins(host(it)) })
        // The flow of an absolute host reads like one in the flow: its band says 10, so the renderer has to ask the host.
        val flow = AbsoluteLayer.split(host("ABSOLUTE"))!!.flow
        assertEquals(10f, com.styleconverter.runtime.core.renderer.ComponentRenderer.blockCollapsePlanFor(flow, true,
            com.styleconverter.runtime.spacing.UaBlockEdgeContext.above(flow, 0)).plan!!.hoistTopPx)
    }

    private val inForce = PlacedInForce { it == "(max-width: 600px)" }

    @Test
    fun `a box stays in its wrapper where its host would lay everything on one spot`() {
        // The layer does not take a box that two insets stretch up to a maximum it cannot tell in px.
        val bar = """Position="ABSOLUTE";Left={"px":0};Right={"px":0};Bottom={"px":0};MaxWidth={"type":"fit-content"}"""
        fun host(head: String, box: String) = tree(card, box("head", "card", head), box("body", "card"), box("text", "body"), box("bar", "body", box))
        fun place(c: IRComponent, layered: Boolean = true) = AncestorLift.resolvePlaceable(c, inForce, layered)
        val levelled = """Position="RELATIVE";ZIndex={"value":1}"""
        assertNull(AbsoluteLayer.split(AncestorLift.resolve(host(levelled, bar), inForce)))
        assertEquals(listOf("head", "body"), place(host(levelled, bar)).children!!.map { it.id })
        // Every other mix is lifted: the layer takes it, or the older branch keeps the column.
        assertEquals(3, place(host(levelled, badge)).children!!.size)
        assertEquals(3, place(host("", bar)).children!!.size)
        assertEquals(2, place(host(levelled, badge), layered = false).children!!.size)
    }

    @Test
    fun `a host that takes boxes out of its wrappers places them itself`() {
        // A dialog, a header, a picture with a ratio: layout does not know their width, and the layer serves them all the same.
        for (host in listOf("""Position="FIXED"""", """Position="STICKY"""", """Position="ABSOLUTE"""", """Position="RELATIVE";AspectRatio={"ratio":{"w":16,"h":9}}""")) {
            val whole = AncestorLift.resolvePlaceable(tree(box("card", null, host), box("body", "card"), box("words", "body"), box("badge", "body", badge)), inForce, true)
            assertTrue(host, AbsoluteLayer.serves(whole, composed = true, known = false, horizontal = true))
            assertEquals(host, listOf("badge"), AbsoluteLayer.split(whole)!!.above.map { it.child.id })
        }
        // A relative box whose tree is as it was keeps what it had.
        assertEquals(listOf(false, true), listOf(false, true).map { AbsoluteLayer.serves(tree(card), composed = true, known = it, horizontal = true) })
        assertEquals(false, AbsoluteLayer.serves(tree(box("bar", null, """Position="FIXED"""")), composed = true, known = false, horizontal = false))
    }

    @Test
    fun `the content of a positioned fieldset holds its absolute boxes`() {
        fun content(position: String, kid: String): IRComponent {
            val set = tree(box("set", null, position, """"meta":{"sourceTag":"fieldset"}"""), box("legend", "set", "", """"meta":{"sourceTag":"legend"}"""), box("kid", "set", kid))
            return com.styleconverter.runtime.borders.FieldsetBox.resolve(set, hasBox = true)!!.children!!.single().children!![1]
        }
        fun position(c: IRComponent) = c.properties.lastOrNull { it.type == "Position" }?.data.toString()
        assertEquals("\"RELATIVE\"", position(content("""Position="RELATIVE"""", badge)))
        assertEquals(listOf("kid"), AbsoluteLayer.split(content("""Position="RELATIVE"""", badge))!!.above.map { it.child.id })
        assertEquals(listOf("null", "null"), listOf(position(content("""Position="RELATIVE"""", "")), position(content("", badge))))
        // What the legend holds is painted elsewhere.
        val set = AncestorLift.resolve(tree(box("set", null, """Position="RELATIVE"""", """"meta":{"sourceTag":"fieldset"}"""), box("legend", "set", "", """"meta":{"sourceTag":"legend"}"""),
            box("tag", "legend", """Position="ABSOLUTE";ZIndex={"value":1}"""), box("body", "set"), box("kid", "body", badge)))
        val inside = com.styleconverter.runtime.borders.FieldsetBox.resolve(set, hasBox = true)!!.children!!.single().children!![1]
        assertEquals(listOf("tag", "kid") to listOf("kid"), set.paintOrder!!.map { it.id } to inside.paintOrder!!.map { it.id })
    }

    @Test
    fun `an absolute box without absolute children is drawn as it is`() {
        fun split(position: String) = AbsoluteLayer.split(tree(box("tip", null, "Position=\"$position\""), box("text", "tip", """MarginTop={"px":12}""")))
        assertEquals(listOf(true, false, false), listOf("RELATIVE", "ABSOLUTE", "FIXED").map { split(it) != null })
    }

    @Test
    fun `without a layer only a relative block takes the box`() {
        fun lifts(host: String, first: String = "") = AncestorLift.resolvePlaceable(tree(box("card", null, host), box("head", "card", first), box("body", "card"),
            box("words", "body"), box("badge", "body", badge)), inForce, layered = false).children!!.size == 3
        assertEquals(listOf(true, false, false, false, false), listOf(lifts("""Position="RELATIVE""""), lifts("""Position="STICKY""""), lifts("""Position="FIXED""""),
            lifts("""Transform={"type":"functions","list":[{"fn":"translateX","x":{"px":0}}]}"""), lifts("""Position="RELATIVE"""", """Float="LEFT"""")))
    }

    @Test
    fun `a box that stayed in its wrapper covers what comes before it`() {
        val still = """Position="ABSOLUTE""""
        fun later(vararg more: String) = PaintedItem.above(PaintedItem.inOrder(tree(card, box("new", "card", badge), box("body", "card"),
            box("text", "body", """Position="RELATIVE""""), *more)), setOf("new"))?.map { it.id }
        assertEquals(listOf("new", "text"), later())
        assertNull(later(box("menu", "body", still)))
        assertEquals(listOf("new", "last"), later(box("menu", "body", still), box("last", "body", """Position="RELATIVE"""")))
        // A fixed box is drawn by the page, above all of this; one without an inset stays here.
        assertNull(later(box("menu", "body", """Position="FIXED"""")))
        assertEquals(listOf("new", "text"), later(box("menu", "body", """Position="FIXED";Top={"px":0};ZIndex={"value":50}""")))
        assertNull(later(box("moved", "body", """Transform={"type":"functions","list":[{"fn":"translateX","x":{"px":0}}]}"""), box("menu", "moved", """Position="FIXED";Top={"px":0};ZIndex={"value":50}""")))
        // One before the text covers it by its level only.
        fun after(level: Int) = PaintedItem.above(listOf(PaintedItem("new", 0, false), PaintedItem("menu", level, false), PaintedItem("text", 0, true)), setOf("new"))
        assertEquals(listOf(true, false), listOf(after(0) != null, after(1) != null))
    }

    @Test
    fun `a box in vertical lines stays in its wrapper`() {
        fun lifts(own: String, around: String) = AncestorLift.resolvePlaceable(tree(box("card", null, "Position=\"ABSOLUTE\"$own"), box("body", "card"), box("badge", "body", badge)),
            PlacedInForce(around = listOf(com.styleconverter.runtime.core.ir.IRProperty("WritingMode", kotlinx.serialization.json.JsonPrimitive(around)))) { true }, true).children!!.size == 2
        assertEquals(listOf(true, false, true), listOf(lifts("", "HORIZONTAL_TB"), lifts("", "VERTICAL_RL"), lifts(";WritingMode=\"HORIZONTAL_TB\"", "VERTICAL_RL")))
    }

    @Test
    fun `a state of the box keeps the share of its wrapper`() {
        val whole = AncestorLift.resolve(tree(card, box("body", "card", """Opacity={"alpha":0.5}"""), box("badge", "body", badge,
            """"selectors":[{"condition":"active","properties":[{"type":"Opacity","data":{"alpha":0.8}},{"type":"ZIndex","data":{"value":7}},{"type":"Width","data":{"type":"length","px":9}}]}]""")), inForce)
        val state = child(whole, "badge").selectors.single().properties
        assertEquals(0.4f, com.styleconverter.runtime.color.ColorExtractor.extractOpacity(state.first { it.type == "Opacity" }.data)!!, 1e-4f)
        // The wrapper is a stacking context: the level is its level too.
        assertEquals(listOf("Opacity", "Width"), state.map { it.type })
    }

    @Test
    fun `a block of the box does not undo what its wrapper adds`() {
        val whole = AncestorLift.resolve(tree(card, box("body", "card", """Opacity={"alpha":0.5}"""),
            box("badge", "body", badge, phone.format("""{"type":"Opacity","data":{"alpha":0.8}},{"type":"Width","data":{"type":"length","px":9}}"""))), inForce)
        fun alpha(c: IRComponent) = com.styleconverter.runtime.color.ColorExtractor.extractOpacity(child(c, "badge").properties.last { it.type == "Opacity" }.data)!!
        assertEquals(0.4f, alpha(whole), 1e-4f)
        assertSame(whole, AncestorLift.resolve(whole, inForce))
        assertEquals(listOf("Width"), child(whole, "badge").media.single().properties.map { it.type })
    }

    @Test
    fun `the page and its boxes agree on what is lifted`() {
        val pinned = """Position="FIXED";Top={"px":0}"""
        val page = listOf(tree(box("main", null), box("side", "main", """Top={"px":0}""", phone.format("""{"type":"Position","data":"FIXED"}""")),
            box("head", "main", pinned, phone.format("""{"type":"Position","data":"STATIC"}""")), box("foot", "main", pinned)))
        val placed = PlacedInForce.page(page, 390f, false)
        assertEquals(listOf("side", "foot"), CanvasRootHoist.collectCanvasHoisted(placed).map { it.id })
        // Asked again each box says the same, and it is the same one: the overlay knows its box by identity.
        assertSame(placed.single(), AncestorLift.resolvePlaceable(placed.single(), inForce, true))
        assertSame(page.single().children, PlacedInForce.page(page, 700f, false).single().children)
    }

    @Test
    fun `an item keeps the margins of its children`() {
        val flex = AbsoluteLayer.Items().below(tree(box("row", null, """Display="FLEX"""")))
        val inside = flex.below(tree(card))
        assertEquals(listOf(false, true, false), listOf(flex.isItem, inside.isItem, inside.below(tree(card)).isItem))
        assertTrue(AbsoluteLayer.keepsMargins(tree(card), isItem = true))
    }

    @Test
    fun `a wrapper that moves contains the box`() {
        val moving = PlacedInForce(mapOf("in" to stops("Translate", """{"x":{"px":9}}""")))
        val t = tree(card, box("body", "card", runs), box("badge", "body", badge))
        assertSame(t, AncestorLift.resolve(t, moving))
        assertEquals("badge", child(AncestorLift.resolve(t), "badge").id)
    }

    @Test
    fun `an absolute box in an item with a level is painted at that level`() {
        val flex = box("card", null, """Position="RELATIVE";Display="FLEX"""")
        val items = PaintedItem.inOrder(tree(flex, box("shade", "card", badge), box("item", "card", """ZIndex={"value":1}"""), box("badge", "item", badge)))
        assertEquals(listOf(PaintedItem("shade", 0, false), PaintedItem("item", 1, true), PaintedItem("badge", 1, false)), items)
    }

    @Test
    fun `a box in columns or behind paint containment is not drawn elsewhere`() {
        // `contain: paint` makes a stacking context, which is painted as one box (css-contain-2 §3.5).
        for ((edge, ids) in listOf("""ColumnCount={"count":2}""" to listOf("shade"), """Contain=["PAINT"]""" to listOf("shade", "body"))) {
            assertEquals(edge, ids, PaintedItem.inOrder(tree(card, box("shade", "card", badge),
                box("body", "card", edge), box("text", "body", """Position="RELATIVE""""))).map { it.id })
        }
    }

    @Test
    fun `the side a static place starts on comes from the containing block too`() {
        val rtl = box("card", null, """Position="RELATIVE";Direction="RTL"""")
        val whole = AncestorLift.resolve(tree(rtl, box("body", "card"), box("badge", "body", """Position="ABSOLUTE";Top={"px":8}""")))
        assertEquals(1f, child(whole, "badge").staticPlace!!.share.x)
    }
}
