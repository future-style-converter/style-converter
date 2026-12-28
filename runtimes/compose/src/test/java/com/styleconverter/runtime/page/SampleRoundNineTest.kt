package com.styleconverter.runtime.page

// Wave 60, round 9 (lane android): what the seventh check found on the phones. Every document is a row of the checker's
// pages as the converter writes it (RowsNine); each test was seen failing without its rule.

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.styleconverter.runtime.borders.image.BorderImageGradient
import com.styleconverter.runtime.borders.image.BorderImageInstead
import com.styleconverter.runtime.color.BackgroundImageConfig
import com.styleconverter.runtime.color.ColorApplier
import com.styleconverter.runtime.color.ColorExtractor
import com.styleconverter.runtime.columns.ColumnTextAmongBlocks
import com.styleconverter.runtime.columns.MulticolLinesDown
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.BoxLine
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.layout.flexbox.ItemPaintOrder
import com.styleconverter.runtime.layout.position.AbsoluteLayer
import com.styleconverter.runtime.layout.position.AbsoluteMount
import com.styleconverter.runtime.layout.position.StackingContext
import com.styleconverter.runtime.table.ColumnGrounds
import com.styleconverter.runtime.table.EmptyCellsHide
import com.styleconverter.runtime.table.TableLeastWidths
import com.styleconverter.runtime.table.TableSpanGrid
import com.styleconverter.runtime.typography.CssFontFamilyResolver
import com.styleconverter.runtime.typography.MonospaceFace
import com.styleconverter.runtime.typography.TextEmphasisStyle
import com.styleconverter.runtime.typography.TypographyExtractor
import com.styleconverter.runtime.typography.inline.InlineRunFold
import com.styleconverter.runtime.typography.inline.InlineSpanRing
import com.styleconverter.runtime.typography.inline.MemberEmphasis
import com.styleconverter.runtime.typography.wrapping.LastLineAlign
import com.styleconverter.runtime.widgets.DarkControls
import com.styleconverter.runtime.widgets.NativeFrame
import com.styleconverter.runtime.widgets.StyledControl
import com.styleconverter.runtime.widgets.UAWidgetsGeometry
import com.styleconverter.runtime.widgets.UAWidgetsResolve
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleRoundNineTest {

    private fun root(doc: String) = PageExcerpts.root(doc)
    /** The boxes as they come from the wire, before the runtime rewrites them. */
    private fun raw(doc: String): IRComponent {
        val boxes = IRDocumentDecoder.decode(doc).components
        fun tree(c: IRComponent): IRComponent = c.copy(children = boxes.filter { it.slot?.parent == c.id }.map(::tree).ifEmpty { null })
        return tree(boxes.first())
    }
    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun tag(doc: String, tag: String) = all(raw(doc)).filter { it._tag == tag }
    private fun word(c: IRComponent, type: String) = ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)

    /** compositing-1 §3.2: a box whose layers are blended paints its background as one group of its own. */
    @Test fun blendedLayersAreAGroup() {
        val box = all(root(RowsNine.blend)).first { c -> c.properties.any { it.type == "BackgroundBlendMode" } }
        fun config(c: IRComponent) = ColorExtractor.extractColorConfig(c.properties.map { it.type to it.data })
        assertTrue(ColorApplier.blends(config(box)))
        assertFalse(ColorApplier.blends(config(box.copy(properties = box.properties.filterNot { it.type == "BackgroundBlendMode" }))))
    }

    /** CSS 2.1 §17.6.1.1: a cell with a no-break space is not empty, one with white space is. */
    @Test fun aNoBreakSpaceIsAContent() {
        val table = tag(RowsNine.emptyCells, "table").first()
        val cells = all(EmptyCellsHide.applied(table)).filter { it._tag == "td" }
        val painted = cells.map { c -> c.properties.lastOrNull { it.type == "BorderTopColor" }?.data.toString().contains("\"a\":0").not() }
        assertEquals(cells.map { it._text.orEmpty().any { c -> c !in " \t\r\n" } }, painted)
        assertTrue(cells.any { it._text == "\u00A0" })
    }

    /** css-ui-4 §7.2: a field without the browser's look keeps the browser's size, whatever font the page gives it. */
    @Test fun aBareFieldKeepsItsSize() {
        val field = tag(RowsNine.field, "input").single()
        val drawn = StyledControl.resolve(field)!!
        assertNotNull(PageExcerpts.px(drawn, "Width"))
        assertTrue(all(drawn).any { it._text == "styled field" })
        assertNotNull(StyledControl.resolve(tag(RowsNine.area, "textarea").single()))
        assertNotNull(StyledControl.resolve(tag(RowsNine.area, "select").single()))
    }

    /** css-ui-4 §4.1: `field-sizing: content` with the browser's own look. */
    @Test fun aFieldInALineIsAsWideAsItsText() {
        val field = tag(RowsNine.contentField, "input").first()
        assertTrue(NativeFrame.needsBox(field, "input", "text"))
        assertNull(StyledControl.resolve(field)!!.properties.firstOrNull { it.type == "Width" })
        val select = tag(RowsNine.contentSelect, "select").first()
        assertTrue(StyledControl.isContentSized(select))
        val arrow = StyledControl.resolve(select)!!.properties.single { it.type == "RuntimeSelectArrow" }.data.toString()
        assertEquals("[\"Short\"]", arrow)
    }

    /** CSS 2.1 Appendix E: in a stacking context a negative box stands over the ground of its host. */
    @Test fun aNegativeBoxStaysInItsContext() {
        val host = all(root(RowsNine.negative)).first { StackingContext.isRoot(it.properties) }
        val red = host.children!!.first { word(it, "Position") == "ABSOLUTE" }
        assertNotNull(AbsoluteMount.of(red, first = false, isolated = true))
        assertNull(AbsoluteMount.of(red, first = false, isolated = false))
    }

    /** css-text-3 §5.5: `overflow-wrap: anywhere` counts in the least width of a column. */
    @Test fun aLongWordMayBreakInATable() {
        val cell = tag(RowsNine.anywhere, "td").last()
        val said = (tag(RowsNine.anywhere, "table") + cell).flatMap { it.properties }
        assertTrue(TableLeastWidths.anywhere(said, false))
        val grid = TableSpanGrid.Grid(emptyList(), 1, 1, null, anywhere = true)
        val least = TableLeastWidths.of(grid, TableSpanGrid.Cell(cell.copy(properties = emptyList()), 0, 0, 1, 1, false), 400.0, 5.0)
        assertTrue("$least", least < 12.0)
    }

    /** css-backgrounds-3 §5.1: the gradient of a border keeps its colours and its direction. */
    @Test fun aGradientFrameHasItsColours() {
        val css = root(RowsNine.frame).let(::all).firstNotNullOf { c -> c.properties.firstOrNull { it.type == "BorderImageSource" } }.data.toString()
        val text = Regex("(repeating-)?(linear|radial|conic)-gradient\\((?:[^()]|\\([^()]*\\))*\\)").find(css)!!.value
        val gradient = BorderImageGradient.parse(text, Size(200f, 24f)) as BackgroundImageConfig.LinearGradient
        assertTrue(gradient.colorStops.all { it.color.red != it.color.blue })
        assertNull(BorderImageGradient.parse("url(a.png)", Size(10f, 10f)))
    }

    /** HTML §4.10.6: a button shows its children. */
    @Test fun aButtonShowsItsChildren() {
        for (button in tag(RowsNine.label, "button")) {
            assertTrue(NativeFrame.needsBox(button, "button", ""))
            assertTrue(all(StyledControl.resolve(button)!!).any { it._tag == "b" || it._tag == "i" })
        }
    }

    /** CSS 2.1 §17.5.1: the ground of a column shows in its cells; the column has no box of its own. */
    @Test fun aColumnPaintsItsCells() {
        val table = tag(RowsNine.column, "table").single()
        val painted = ColumnGrounds.onCells(table)
        fun has(c: IRComponent) = c.properties.any { it.type == "BackgroundColor" }
        assertTrue(all(table).any { it._tag == "col" && has(it) })
        assertFalse(all(painted).any { it._tag == "col" && has(it) })
        assertEquals(listOf(false, true, false, true), all(painted).filter { it._tag == "td" }.map(::has))
    }

    /** css-multicol-1 §6.1: a paragraph after a spanning heading has its own row of columns. */
    @Test fun columnsGoOnAfterASpanner() {
        val box = all(root(RowsNine.spanner)).first { c -> c._tag == "p" && c.properties.any { it.type == "ColumnCount" } }
        assertNotNull(box._text)
        val before = all(PageExcerpts.root(RowsNine.spanner)).first { it._tag == "h3" }
        assertFalse(before.properties.any { it.type == "ColumnCount" })
        assertTrue(ColumnTextAmongBlocks.applied(box) === box)
    }

    /** css-overflow-4 §5.3: a box that discards what overflows its columns stays one box, or the rows behind the first are all kept. */
    @Test fun aDiscardingBoxIsNotCutIntoRows() {
        val box = all(raw(RowsNine.spanner)).first { c -> c.properties.any { it.type == "ColumnCount" } && c.children.orEmpty().isNotEmpty() }
        assertFalse(ColumnTextAmongBlocks.blocks(box) === box)
        val discarding = box.copy(properties = box.properties + IRProperty("Continue", kotlinx.serialization.json.JsonPrimitive("DISCARD")))
        assertTrue(ColumnTextAmongBlocks.blocks(discarding) === discarding)
    }

    /** css-multicol-1 §7: lines that fit a given height are shared out evenly, and never cut. */
    @Test fun linesInAGivenHeightAreBalanced() {
        val flow = MulticolLinesDown.flow(root(RowsNine.fixedColumns))!!
        assertTrue(flow.decides)
        // Seven lines of 16px in two columns of 108px.
        val plan = MulticolLinesDown.plan(flow.boxes, listOf(MulticolLinesDown.Measured(112, 12, 108)), 2, 1f, flow.room)
        assertEquals(listOf(0 until 64, 64 until 112), plan.columns)
    }

    /** css-text-3 §6.3: the line before a forced break is a last line, and one line alone is one too. */
    @Test fun everyLastLineHasItsSide() {
        val right = LastLineAlign.of(root(RowsNine.lastBreak).properties)!!
        assertEquals(TextAlign.Right, right.last)
        val lines = LastLineAlign.lines("aa bb\ncc", 1000f) { it.length * 10f }!!
        assertEquals(setOf(0, 1), lines.last)
        val sided = right.sided(AnnotatedString("one two\nthree\nfour"), setOf(1, 2))
        assertEquals("one twothreefour", sided.text)
        assertEquals(listOf(7 to 12, 12 to 16), sided.paragraphStyles.map { it.start to it.end })
        assertNotNull(InlineSpanRing.alignment("one two three\nfour", sided.text.replaceFirst("twothree", "two three")))
        val fills = LastLineAlign.of(root(RowsNine.lastJustify).properties)!!
        val one = LastLineAlign.lines(root(RowsNine.lastJustify)._text!!, 340f) { it.length * 7f }!!
        assertTrue(fills.growth(one, 340f, false) { it.length * 7f }.single() > 0f)
    }

    /** css-text-decor-3 §3: an `em` in a sentence has its marks, and the line makes room for them. */
    @Test fun aMemberHasItsMarks() {
        val host = root(RowsNine.marks)
        val plan = InlineRunPlan.resolve(host.runs, host.children)!!
        val out = InlineRunFold.fold(plan.entries, host.children.orEmpty(), host.properties, host.lang)
        assertTrue(out.toString(), out is InlineRunFold.Outcome.Folded)
        val folded = out as InlineRunFold.Outcome.Folded
        val marks = folded.marks.single()
        assertEquals("these words", folded.text.substring(marks.start, marks.end))
        assertEquals(TextEmphasisStyle.FILLED_DOT, marks.config.style)
        assertEquals(4, MemberEmphasis.extra(13f, 16f))
        assertEquals(0, MemberEmphasis.extra(13f, 40f))
    }

    /** CSS 2.1 §10.8: controls stand on the line of the page's letters, not on one of 16px. */
    @Test fun aLineOfControlsHasThePagesLetters() {
        assertTrue(BoxLine.hasOwnLetters(root(RowsNine.contentField)))
        assertFalse(BoxLine.hasOwnLetters(tag(RowsNine.contentField, "input").first()))
    }

    /** css-flexbox-1 §4.3: an item paints in the order of its `z-index` without being positioned. */
    @Test fun anItemHasAPlaceInDepth() {
        val items = root(RowsNine.items).children!!
        assertTrue(items.take(2).all { ItemPaintOrder.of(it) != androidx.compose.ui.Modifier })
        assertTrue(ItemPaintOrder.of(root(RowsNine.items)) == androidx.compose.ui.Modifier)
    }

    /** HTML §15.3 and css-flexbox-1 §3: the margins of the sheet belong to a paragraph that is a flex item too. */
    @Test fun aParagraphInARowOfBoxesKeepsItsMargins() {
        val items = root(RowsNineMore.items).children!!
        val sheet = items.filter { it._tag == "p" && it.properties.none { p -> p.type == "MarginTop" && p in raw(RowsNineMore.items).children!!.flatMap { c -> c.properties } } }
        assertTrue(sheet.isNotEmpty())
        assertTrue(sheet.all { PageExcerpts.px(it, "MarginTop") == PageExcerpts.px(it, "MarginBottom") && PageExcerpts.px(it, "MarginTop")!! > 0 })
    }

    /** CSS 2.1 Appendix E: words that a shape lets into the box of a float stand over it. */
    @Test fun wordsStandOverAFloatWithAShape() {
        val box = raw(RowsNineMore.shape)
        assertFalse(FloatFlowItems.isWordsOnly(box.children!!.single()))
        assertTrue(FloatFlowItems.isWordsOnly(box.copy(children = null)))
        assertFalse(FloatFlowItems.isWordsOnly(tag(RowsNine.label, "button").first()))
    }

    /** css-fonts-4 §2.8: the platform's monospace is asked for the one weight it has. */
    @Test fun aWeightTheFaceLacksIsNotMade() {
        val allowed = TypographyExtractor.extractFontSynthesisConfig(root(RowsNineMore.weight).properties.map { it.type to it.data })
        val mono = TextStyle(fontFamily = CssFontFamilyResolver.resolveEntry("monospace"), fontWeight = FontWeight.Bold)
        assertEquals(FontWeight.Normal, MonospaceFace.plain(mono, allowed).fontWeight)
        assertEquals(FontWeight.Bold, MonospaceFace.plain(mono.copy(fontFamily = FontFamily.Default), allowed).fontWeight)
        assertEquals(mono, MonospaceFace.plain(mono, TypographyExtractor.extractFontSynthesisConfig(emptyList())))
    }

    /** CSS 2.1 §17.5.3: a cell with a height of its own places its words by `vertical-align`; the tracks do that. */
    @Test fun wordsStandInTheMiddleOfAHighCell() {
        val grid = TableSpanGrid.of(raw(RowsNineMore.cells))
        assertNotNull(grid)
        assertTrue(grid!!.cells.any { it.leastHeight > 0 && it.fixedWidth })
    }

    /** css-backgrounds-3 §2.7: every layer has its own painting area, as in the frame made of two gradients. */
    @Test fun eachLayerHasItsOwnCut() {
        val box = all(root(RowsNineMore.twoAreas)).first { c -> c.properties.any { it.type == "BackgroundClip" } }
        val config = ColorExtractor.extractColorConfig(box.properties.map { it.type to it.data })
        assertEquals(listOf(true, false), config.layerClipInsets.map { it.hasInsets })
        assertNull(config.backgroundClipInsets)
    }

    /** css-break-3 §3.3: where orphans and widows cannot both be had, Chrome keeps the orphans. */
    @Test fun threeLinesAreTwoAndOne() {
        val row = all(root(RowsNineMore.threeLines)).first { c -> c._tag == "p" && c.properties.any { it.type == "ColumnCount" } }
        val boxes = MulticolLinesDown.flow(row)!!.boxes
        fun plan(columns: Int, vararg lines: Int) = MulticolLinesDown.plan(List(lines.size) { boxes.single() },
            lines.map { MulticolLinesDown.Measured(it * 16, 12, it * 16 - 4) }, columns).columns.map { (it.last - it.first + 1) / 16 }
        assertEquals(listOf(2, 1), plan(2, 3))
        assertEquals(listOf(2, 2, 1), plan(3, 5))
        assertEquals(listOf(3, 2, 2), plan(3, 7))
        assertEquals(listOf(3, 1), plan(2, 1, 3))
        assertEquals(listOf(5, 4), plan(2, 3, 3, 3))
        assertEquals(listOf(2), plan(2, 2))
    }

    /** HTML §15.3: paragraphs in columns have the margins of the sheet; one beside a cut is dropped (css-break-3 §5.2). */
    @Test fun paragraphsInColumnsKeepTheirMargins() {
        val boxes = MulticolLinesDown.flow(all(root(RowsNineMore.paragraphs)).first { c -> c.properties.any { it.type == "ColumnCount" } })!!.boxes
        assertEquals(listOf(13f, 13f, 13f), boxes.map { it.marginTop })
    }

    /** css-color-adjust-1 §2.2: a range and a progress in a dark page have dark tracks, and no plate behind them. */
    @Test fun barsFollowTheScheme() {
        val drawn = all(root(RowsNineMore.bars))
        val range = drawn.first { it._tag == "input" }
        assertTrue(range.properties.none { it.type == "BackgroundColor" })
        assertTrue(listOf(range, drawn.first { it._tag == "progress" }).all { UAWidgetsResolve.resolve(it)!!.dark })
        assertEquals(0xFF3B3B3BL, DarkControls.barInk(UAWidgetsGeometry.CHROME))
        assertEquals(0xFF6B6B6BL, DarkControls.ink(UAWidgetsGeometry.CHROME))
    }

    /** CSS 2.1 Appendix E: the ground of a button that a `::before` with `z-index: -1` paints lies under its label. */
    @Test fun aGeneratedGroundLiesUnderTheLabel() {
        val button = all(root(RowsNineMore.ground)).first { it._tag == "a" }
        val ground = button.children!!.first { it.id.endsWith("::before") }
        assertEquals(-1, ItemPlacementExtractor.zIndex(ground.properties))
        assertTrue(AbsoluteLayer.split(button)!!.above.single().level < 0)
        // The bar behind words, in a span that is no stacking context.
        val open = button.copy(properties = button.properties.filterNot { it.type == "ZIndex" })
        assertTrue(AbsoluteLayer.split(open)!!.above.single().level < 0)
    }

    /** css-backgrounds-3 §5: the picture is drawn instead of the border, which was a black frame under its clear corners. */
    @Test fun aBorderPictureStandsAlone() {
        fun sides(box: IRComponent) = box.properties.filter { it.type.matches(Regex("Border(Top|Right|Bottom|Left)Color")) }
        val framed = all(root(RowsNineMore.picture)).first { b -> b.properties.any { it.type == "BorderImageSource" } }
        assertEquals(4, sides(framed).size)
        assertTrue(sides(framed).all { ValueExtractors.extractColor(it.data)!!.alpha == 0f })
        // A picture that cannot be read leaves the sides to be drawn (§5.1).
        val file = framed.copy(properties = framed.properties.filterNot { it.type.endsWith("Color") || it.type == "BorderImageSource" } +
            IRProperty("BorderImageSource", Json.parseToJsonElement("""{"type":"url","url":"frame.png"}""")))
        assertTrue(sides(BorderImageInstead.applied(file)).isEmpty())
    }
}
