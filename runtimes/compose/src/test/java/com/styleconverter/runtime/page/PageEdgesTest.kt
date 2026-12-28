package com.styleconverter.runtime.page

// Wave 60, round 3 (lane android), unit 4: side margins of the sheet, shares of a width, pictures, tracks.
// Every document is CheckerRows' or the test's own words; each test was seen failing without its rule.

import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.images.ObjectFitExtractor
import com.styleconverter.runtime.images.PagePictures
import com.styleconverter.runtime.layout.LineWidth
import com.styleconverter.runtime.layout.grid.GridTrackForms
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class PageEdgesTest {

    private fun all(c: IRComponent): List<IRComponent> = listOf(c) + c.children.orEmpty().flatMap(::all)
    private fun tagged(doc: String, tag: String) = all(PageExcerpts.root(doc)).first { it._tag == tag }

    /** HTML §15.3.3: a quotation stands 40px in on both sides, a description on the start side. */
    @Test fun sideMarginsOfTheSheet() {
        val quote = tagged(CheckerRows.blockquoteSides, "blockquote")
        assertEquals(40.0, PageExcerpts.px(quote, "MarginLeft")!!, 0.0)
        assertEquals(40.0, PageExcerpts.px(quote, "MarginRight")!!, 0.0)
        assertEquals(40.0, PageExcerpts.px(tagged(CheckerRows.definitions, "dd"), "MarginLeft")!!, 0.0)
    }

    /** CSS 2.1 §10.2: `width: 50%; margin-left: 25%` is half of the container, not of the room left. */
    @Test fun aShareIsOneOfTheContainer() {
        val box = PageExcerpts.root(CheckerRows.halfBeside).children!!.first()
        val out = LineWidth.shareBesideMargins(box.properties, ContainingBlock(lineWidthPx = 340f))
        assertEquals("170.0", Regex("\"px\":([0-9.]+)").find(out.last { it.type == "Width" }.data.toString())!!.groupValues[1])
    }

    /** css-images-3 §4.6: `object-position: 10px 5px`. */
    @Test fun aPicturePlacedInPixels() {
        val picture = tagged(CheckerRows.offsetNone, "img")
        val place = ObjectFitExtractor.extractObjectFitConfig(picture.properties.map { it.type to it.data }).alignment
        val at = place.align(IntSize(50, 50), IntSize(100, 100), LayoutDirection.Ltr)
        assertEquals(10 to 5, at.x to at.y)
    }

    /** CSS 2.1 §10.5 and css-flexbox-1 §9.4: the height comes from the parent. */
    @Test fun heightsOfPictures() {
        assertEquals(50.0, PageExcerpts.px(tagged(CheckerRows.fullHeight, "img"), "Height")!!, 0.0)
        assertEquals(60.0, PageExcerpts.px(tagged(CheckerRows.flexPicture, "img"), "Height")!!, 0.0)
        assertEquals(1f, PagePictures.declaredRatio(tagged(CheckerRows.squareCover, "img").properties.map { it.type to it.data })!!, 0f)
    }

    /** css-grid-1 §7.2.3.2: `repeat(auto-fill, 90px)` in 342px with a gap of 6px makes three columns. */
    @Test fun tracksThatFill() {
        val tracks = GridTrackForms.read(PageExcerpts.root(CheckerRows.fillTracks).properties.first { it.type == "GridTemplateColumns" }.data)!!
        assertEquals(3, tracks.repeat!!.writeOut(342f, 6f, 5, 1f).size)
    }
}
