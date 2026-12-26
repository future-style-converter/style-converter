package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Wave 59 (lane L8, U6): `repeat(auto-fill, 90px)` in a fit-content box. Twin: SwiftUI GridFewestRepeatTests.swift. */
class GridFewestRepeatTest {

    /** The green box of css-values/calc-size/calc-size-grid-repeat as converted. */
    private val fitContent = """
        {"irVersion":2,"minReaderVersion":2,"components":[
        {"id":"wpt__css-values__calc-size__calc-size-grid-repeat__1-125","name":"wpt__css-values__calc-size__calc-size-grid-repeat__1","properties":[{"type":"Width","data":"fit-content"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Height","data":{"type":"length","px":100}}]},
        {"id":"calc-size__calc-size-grid-repeat__1__0-126","name":"calc-size__calc-size-grid-repeat__1__0","properties":[{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"PaddingTop","data":{"px":5}},{"type":"PaddingRight","data":{"px":5}},{"type":"PaddingBottom","data":{"px":5}},{"type":"PaddingLeft","data":{"px":5}},{"type":"Display","data":"GRID"},{"type":"GridTemplateColumns","data":[{"repeat":"auto-fill","tracks":[{"px":90}]}]},{"type":"MinWidth","data":{"type":"length","px":60}},{"type":"MaxWidth","data":{"type":"calc-size","basis":"min-content","factor":1000,"offsetPx":0,"original":"calc-size(min-content, size * 1000)"}}],"slot":{"parent":"wpt__css-values__calc-size__calc-size-grid-repeat__1-125"}}
        ]}
    """.trimIndent()

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun width(c: IRComponent) =
        c.properties.lastOrNull { it.type == "Width" }?.let { ValueExtractors.extractDp(it.data)?.value }

    @Test
    fun `the grid is one repetition and its padding wide`() {
        val grid = GridSoleItem.rewrite(roots(fitContent)).single().children!!.single()
        assertEquals(100f, width(grid))
        assertEquals("[{\"px\":90}]", grid.properties.single { it.type == "GridTemplateColumns" }.data.toString())
        assertEquals(0, grid.properties.count { it.type == "MaxWidth" })
    }

    /** The document with a minimum of its box, and without the maximum of its grid. */
    private fun withLeast(min: String) = fitContent
        .replace("\"data\":\"fit-content\"}", "\"data\":\"fit-content\"},{\"type\":\"MinWidth\",\"data\":$min}")
        .replace(Regex(",\\{\"type\":\"MaxWidth\".*?\\)\"\\}\\}"), "")

    @Test
    fun `a px minimum of the box is a width the grid fills`() {
        fun grid(min: Int) = GridFewestRepeat.resolve(roots(withLeast("{\"type\":\"length\",\"px\":$min}")).single()).children!!.single()
        fun tracks(c: IRComponent) = c.properties.single { it.type == "GridTemplateColumns" }.data.toString()
        // 200 px less 10 of padding hold two tracks of 90 px; 100 px are one repetition.
        assertEquals(200f, width(grid(200)))
        assertEquals("[{\"px\":90},{\"px\":90}]", tracks(grid(200)))
        assertEquals(100f, width(grid(100)))
        assertEquals("[{\"px\":90}]", tracks(grid(100)))
        // A percentage is not known before the layout, as a gap or as the minimum.
        val gap = roots(withLeast("{\"type\":\"length\",\"px\":200}").replace("{\"type\":\"Display\"",
            "{\"type\":\"ColumnGap\",\"data\":{\"type\":\"percentage\",\"percentage\":5}},{\"type\":\"Display\"")).single()
        assertSame(gap, GridFewestRepeat.resolve(gap))
        val percent = roots(withLeast("{\"type\":\"percentage\",\"percentage\":100}")).single()
        assertSame(percent, GridFewestRepeat.resolve(percent))
    }

    @Test
    fun `a wider minimum, a px maximum or a box with a width of its own keeps the repeat`() {
        fun same(from: String, to: String) {
            val box = roots(fitContent.replace(from, to)).single()
            assertSame(box, GridFewestRepeat.resolve(box))
        }
        same("\"px\":60", "\"px\":101")
        same("\"type\":\"calc-size\"", "\"type\":\"length\",\"px\":95")
        same("\"fit-content\"", "{\"type\":\"length\",\"px\":300}")
        same("auto-fill", "auto-fit")
    }
}
