package com.styleconverter.runtime.page

// Wave 60, round 10 (lane android): what the ninth check found on the phones. Every document is a row of the checker's
// pages, or of the page drawn for their faults, as the converter writes it (RowsTen); each test was seen failing without its rule.

import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.columns.ColumnListItems
import com.styleconverter.runtime.columns.MulticolLinesDown
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.layout.KnownWidth
import com.styleconverter.runtime.layout.flexbox.FlexFlowItem
import com.styleconverter.runtime.layout.position.AbsoluteLayer
import com.styleconverter.runtime.lists.ListOrdinal
import com.styleconverter.runtime.sizing.SizingExtractor
import com.styleconverter.runtime.widgets.ButtonContent
import com.styleconverter.runtime.widgets.StyledControl
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleRoundTenTest {

    private fun root(doc: String) = PageExcerpts.root(doc)
    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun made(doc: String) = all(root(doc)).filter { it.id.endsWith("::before") }
    private fun pairs(c: IRComponent) = c.properties.map { it.type to it.data }

    /** CSS 2.2 appendix E: the ground of a note is drawn beside a heading and words, which are not one line. */
    @Test fun aGroundStandsBesideAHeadingAndWords() {
        val note = root(RowsTen.note)
        assertEquals(1, made(RowsTen.note).size)
        assertEquals(2, note.runs!!.size)
        val split = AbsoluteLayer.split(note)!!
        assertEquals(1, split.above.size)
        assertTrue(split.above.single().level < 0)
        assertEquals(note.runs, split.flow.runs)
    }

    /** … and is hidden under the ground of a box round it, unless that box is the stacking context. */
    @Test fun aGroundHidesWhatLiesUnderIt() {
        assertEquals(0, made(RowsTen.linkOnGround).size)
        assertEquals(0, made(RowsTen.ground).size)
        assertEquals(1, made(RowsTen.context).size)
    }

    /** css-flexbox-1 §9.7: the line's width holds the margins, so 100% of it is not the picture and its margins. */
    @Test fun aPictureIsNotWiderByItsMargin() {
        val avatar = root(RowsTen.byline).children!!.first()
        val item = FlexFlowItem.of(avatar, row = true, alignItems = FlexFlowItem.Align.CENTER, ratio = 1f, natural = 40f)
        assertEquals(36f, item.main!!.px, 0f)
        assertEquals(0f, SizingExtractor.extractSizingConfig(pairs(item.component), wptCaptureMode = true).marginX, 0f)
        // A width of the author still counts from the containing block (CSS 2.1 §10.2).
        assertEquals(8f, SizingExtractor.extractSizingConfig(pairs(avatar), wptCaptureMode = true).marginX, 0f)
    }

    private class Content(private val wide: Int, private val high: Int, private val base: Int = AlignmentLine.Unspecified) : Measurable {
        var at: IntOffset? = null
        override val parentData: Any? = null
        override fun minIntrinsicWidth(height: Int) = wide
        override fun maxIntrinsicWidth(height: Int) = wide
        override fun minIntrinsicHeight(width: Int) = high
        override fun maxIntrinsicHeight(width: Int) = high
        override fun measure(constraints: Constraints): Placeable = object : Placeable() {
            init { measuredSize = IntSize(maxOf(wide, constraints.minWidth), maxOf(high, constraints.minHeight)) }
            override fun get(alignmentLine: AlignmentLine) = base
            override fun placeAt(position: IntOffset, zIndex: Float, layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?) { at = position }
        }
    }

    private object Scope : MeasureScope {
        override val density = 1f
        override val fontScale = 1f
        override val layoutDirection = LayoutDirection.Ltr
    }

    /** HTML, "Button layout": the content stands in the middle of the height that the row gives. */
    @Test fun aStretchedButtonCentresItsContent() {
        val go = root(RowsTen.search).children!![0].children!![1]
        assertTrue(ButtonContent.isMarked(go))
        fun top(height: Int): Pair<Int, Int> {
            val content = Content(20, 16)
            val result: MeasureResult = with(ButtonContent.around(go)) { Scope.measure(content, Constraints(minHeight = height)) }
            result.placeChildren()
            return result.height to content.at!!.y
        }
        assertEquals(36 to 10, top(36))
        assertEquals(16 to 0, top(0))
        // Blink's line of 15px letters is 14 above and 3 below: they stand a px under the middle of a line of 18.
        val letters = Content(20, 18, base = 14)
        with(ButtonContent(15f)) { Scope.measure(letters, Constraints(minHeight = 28)) }.placeChildren()
        assertEquals(6, letters.at!!.y)
        // A flex box places its content itself.
        assertFalse(all(root(RowsTen.download)).any(ButtonContent::isMarked))
    }

    private fun kind(c: IRComponent) = KnownWidth.kind(c, c.properties, composed = true, isItem = false)

    /** HTML, "Button layout": `width: auto` is `fit-content`, also for a button that is a block or a flex box. */
    @Test fun aBlockButtonIsAsWideAsItsContent() {
        for (doc in listOf(RowsTen.block, RowsTen.send, RowsTen.download)) assertEquals(KnownWidth.Kind.SHRINKS, kind(root(doc).children!!.single()))
        fun side(doc: String) = root(doc).children!!.single().let { KnownWidth.tableSide(it, it.properties, composed = true, isItem = false) }
        assertEquals(0.5f, side(RowsTen.block)!!, 0f)
        assertEquals(1f, side(RowsTen.send)!!, 0f)
        assertEquals(0f, side(RowsTen.download)!!, 0f)
        // The column that holds it says how wide it is (css-flexbox-1 §9.4).
        assertFalse(ButtonContent.hugs(root(RowsTen.column).children!!.single().children!!.single().properties))
        // So does a width of its own.
        val wide = IRComponent("b", "b", listOf(IRProperty("Display", JsonPrimitive("BLOCK")), IRProperty("BackgroundColor", JsonPrimitive("red")),
            IRProperty("Width", kotlinx.serialization.json.Json.parseToJsonElement("""{"type":"percentage","value":100}"""))), _tag = "button")
        assertFalse(ButtonContent.hugs(StyledControl.resolve(wide)!!.let { ButtonContent.fitted(it, wide, null) }.properties))
    }

    /** CSS 2.1 §9.5: a figure that runs to the edges of the article does not take the words from the float behind it. */
    @Test fun aWidenedBlockLeavesTheFloatsAlone() {
        val article = root(RowsTen.figure).children!!.single()
        assertTrue(article.flowsAroundFloats)
        assertNull(FloatFlowItems.refusal(article.children!!.first()))
        // With a width of its own its view would not take the wider line.
        val own = article.children!!.first().let { it.copy(properties = it.properties + IRProperty("Width", kotlinx.serialization.json.Json.parseToJsonElement("""{"type":"length","px":100}"""))) }
        assertEquals("negative-margin", FloatFlowItems.refusal(own))
    }

    /** css-flexbox-1 §9.2: the line counts the margin box of an item, also when its margin is negative. */
    @Test fun aNegativeMarginIsPartOfTheItem() {
        val row = root(RowsTen.pulled).children!!.single()
        assertEquals(listOf(-6f, -6f, -6f), row.children!!.map { FlexFlowItem.of(it, row = true, alignItems = FlexFlowItem.Align.STRETCH).pulled })
        assertEquals(-12f, FlexFlowItem.of(row.children!!.first(), row = true, alignItems = FlexFlowItem.Align.STRETCH).scaled(2f).pulled, 0f)
    }

    /** css-break-3 §3: a column may end between two items of a list. */
    @Test fun aListRunsDownTheColumns() {
        val columns = root(RowsTen.list).children!!.single()
        assertEquals(6, columns.children!!.size)
        assertEquals(6, MulticolLinesDown.boxes(columns)!!.size)
        val numbered = root(RowsTen.numbers).children!!.single().children!!
        assertEquals(listOf(1, 2, 3, 4, 5), numbered.map { ListOrdinal.ordinals(it.attrs?.start, it.attrs?.reversed == true, it.children!!).single() })
        assertEquals(numbered.size, numbered.map { it.id }.toSet().size)
    }

    /** A box that ends before its content does (css-overflow-4 §5.3) keeps its list whole. */
    @Test fun aListInABoxThatDiscardsStaysWhole() {
        val list = IRComponent("u", "u", children = List(3) { IRComponent("l$it", "l$it", _tag = "li", _text = "x") }, _tag = "ul")
        val box = IRComponent("c", "c", listOf(IRProperty("ColumnCount", JsonPrimitive(2))), children = listOf(list))
        assertEquals(3, ColumnListItems.cut(box).children!!.size)
        val discards = box.copy(properties = box.properties + IRProperty("Continue", JsonPrimitive("DISCARD")))
        assertTrue(ColumnListItems.cut(discards) === discards)
        val painted = box.copy(children = listOf(list.copy(properties = listOf(IRProperty("BackgroundColor", JsonPrimitive("red"))))))
        assertTrue(ColumnListItems.cut(painted) === painted)
        assertNotNull(MulticolLinesDown.boxes(box))
    }
}
