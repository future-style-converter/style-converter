package com.styleconverter.runtime.layout.grid

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.types.ValueExtractors
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L10 (U4) — pins for [GridSoleItem] on verbatim wave57-open
 * documents. The Swift twin (GridSoleItemTests) also draws the grids.
 */
class GridSoleItemTest {

    private fun roots(doc: String): List<IRComponent> = SlotComposer.compose(IRDocumentDecoder.decode(doc))

    private fun data(c: IRComponent, type: String) = c.properties.lastOrNull { it.type == type }?.data?.toString()

    @Test
    fun `a lone auto or 1fr row takes the grid's 100 px min-height`() {
        for (doc in listOf(AUTO_ROWS, FLEX_ROW)) {
            val grid = GridSoleItem.rewrite(roots(doc)).last()
            assertEquals("""[{"px":100.0}]""", data(grid, "GridTemplateRows"))
            // Both items end up at the row's end; `last baseline` alone in its row falls back to it.
            assertEquals("END", ValueExtractors.extractKeyword(grid.children!!.last().properties.last { it.type == "AlignSelf" }.data))
            assertEquals(roots(doc).last().children!!.first(), grid.children!!.first())   // the abspos box is untouched
        }
    }

    @Test
    fun `one auto-fit column and one row is a block with a 100 px block in it`() {
        val grid = GridSoleItem.rewrite(roots(AUTO_FIT)).last().children!!.single()
        assertEquals("\"BLOCK\"", data(grid, "Display"))
        assertTrue(grid.properties.none { it.type.startsWith("Grid") })
        assertEquals("""{"type":"length","px":100.0}""", data(grid.children!!.single(), "Height"))
    }

    @Test
    fun `a filled row, unknown content and a second item keep the document`() {
        for (doc in listOf(ABSOLUTE_006, ALIGNMENT_002)) roots(doc).let { assertSame(it, GridSoleItem.rewrite(it)) }
        val grid = roots(AUTO_ROWS).last()
        val two = grid.copy(children = grid.children!! + grid.children!!.last())
        assertSame(two, GridSoleItem.resolve(two))
    }

    @Test
    fun `the lone column of a vertical grid gives its item its height`() {
        // Chrome: the orange frame fills the 150 px grid. Wave 57 drew it 100 px high.
        val grid = GridSoleItem.rewrite(roots(UPRIGHT)).single()
        assertEquals("""{"type":"length","px":150.0}""", data(grid.children!!.single(), "MinHeight"))
        // Not when the author places the item, or when it has a height of its own.
        val kid = roots(UPRIGHT).single().children!!.single()
        for (own in listOf(IRProperty("JustifySelf", JsonPrimitive("START")), kid.properties.first().copy(type = "Height"))) {
            val doc = roots(UPRIGHT).single().let { it.copy(children = listOf(kid.copy(properties = kid.properties + own))) }
            assertSame(doc, GridSoleItem.rewrite(listOf(doc)).single())
        }
    }

    @Test
    fun `the composed canvas resolves its roots`() {
        assertTrue(source("apps/android-harness/app/src/main/java/com/styleconverter/test/screenshot/ScreenshotCaptureScreen.kt")
            .contains("layout.grid.GridSoleItem.rewrite(floated)"))
    }

    /** The call is inside a @Composable: a source pin, this module's idiom. */
    private fun source(path: String): String {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        return File(requireNotNull(dir) { "repo root not found" }, path).readText()
    }

    private companion object {
        /** css-writing-modes/img-intrinsic-size-contribution-001, its grid. */
        const val UPRIGHT = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"n0","name":"n0","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"Display","data":"GRID"},{"type":"Height","data":{"type":"length","px":150}},{"type":"WritingMode","data":"VERTICAL_LR"}]},{"id":"n1","name":"n1","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}],"slot":{"parent":"n0"}},{"id":"n2","name":"n2","properties":[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"n1"},"meta":{"sourceTag":"img","attrs":{"src":"css/css-writing-modes/support/blue-200x100.png"}}}]}"""
        /** css-contain/contain-inline-size-grid-auto-fit. */
        const val AUTO_FIT = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-grid-auto-fit__0-128","name":"wpt__css-contain__contain-inline-size-grid-auto-fit__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-grid-auto-fit__1-129","name":"wpt__css-contain__contain-inline-size-grid-auto-fit__1","properties":[{"type":"Width","data":{"type":"length","px":100}}]},{"id":"contain-inline-size-grid-auto-fit__1__0-130","name":"contain-inline-size-grid-auto-fit__1__0","properties":[{"type":"Display","data":"GRID"},{"type":"Height","data":{"type":"length","px":100}},{"type":"GridTemplateColumns","data":{"expr":"repeat(auto-fit, minmax(0, 1fr))"}},{"type":"Contain","data":["INLINE_SIZE"]}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-auto-fit__1-129"}},{"id":"contain-inline-size-grid-auto-fit__1__0__0-131","name":"contain-inline-size-grid-auto-fit__1__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"contain-inline-size-grid-auto-fit__1__0-130"}}]}"""
        /** css-contain/contain-inline-size-grid-stretches-auto-rows. */
        const val AUTO_ROWS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__0-136","name":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1-137","name":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1","properties":[{"type":"Display","data":"GRID"},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"GridTemplateRows","data":"auto"},{"type":"Contain","data":["INLINE_SIZE"]}],"meta":{"sourceTag":"grid"}},{"id":"contain-inline-size-grid-stretches-auto-rows__1__0-138","name":"contain-inline-size-grid-stretches-auto-rows__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1-137"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-grid-stretches-auto-rows__1__1-139","name":"contain-inline-size-grid-stretches-auto-rows__1__1","properties":[{"type":"AlignSelf","data":"END"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-stretches-auto-rows__1-137"}}]}"""
        /** css-contain/contain-inline-size-grid-indefinite-height-min-height-flex-row. */
        const val FLEX_ROW = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__0-132","name":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__0","properties":[],"text":"Test passes if there is a filled green square.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1-133","name":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1","properties":[{"type":"Display","data":"GRID"},{"type":"MinHeight","data":{"type":"length","px":100}},{"type":"GridTemplateRows","data":[{"fr":1}]},{"type":"Contain","data":["INLINE_SIZE"]}],"meta":{"sourceTag":"grid"}},{"id":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__0-134","name":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1-133"},"meta":{"role":"ws-after"}},{"id":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__1-135","name":"contain-inline-size-grid-indefinite-height-min-height-flex-row__1__1","properties":[{"type":"AlignSelf","data":"LAST_BASELINE"},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css-contain__contain-inline-size-grid-indefinite-height-min-height-flex-row__1-133"}}]}"""
        /** css-flexbox/abspos/position-absolute-006: the item already fills the grid (passes today). */
        const val ABSOLUTE_006 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-flexbox__abspos__position-absolute-006__0-325","name":"wpt__css-flexbox__abspos__position-absolute-006__0","properties":[],"text":"Test passes if there is a filled green square and no red.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-flexbox__abspos__position-absolute-006__1-326","name":"wpt__css-flexbox__abspos__position-absolute-006__1","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Display","data":"GRID"},{"type":"Position","data":"RELATIVE"}]},{"id":"abspos__position-absolute-006__1__0-327","name":"abspos__position-absolute-006__1__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Display","data":"FLEX"},{"type":"AlignItems","data":"CENTER"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-flexbox__abspos__position-absolute-006__1-326"}},{"id":"abspos__position-absolute-006__1__0__0-328","name":"abspos__position-absolute-006__1__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"abspos__position-absolute-006__1__0-327"}}]}"""
        /** css-display/display-contents-alignment-002: content of unknown height (passes today). */
        const val ALIGNMENT_002 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-display__display-contents-alignment-002__0-005","name":"wpt__css-display__display-contents-alignment-002__0","properties":[],"text":"Test passes if there's a blue square horizontally centered inside the box.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css-display__display-contents-alignment-002__1-006","name":"wpt__css-display__display-contents-alignment-002__1","properties":[{"type":"Display","data":"GRID"},{"type":"Width","data":{"type":"length","px":300}},{"type":"Height","data":{"type":"length","px":300}},{"type":"JustifyItems","data":"CENTER"},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}}]},{"id":"display-contents-alignment-002__1__0-007","name":"display-contents-alignment-002__1__0","properties":[{"type":"Display","data":"CONTENTS"},{"type":"JustifyItems","data":"START"}],"slot":{"parent":"wpt__css-display__display-contents-alignment-002__1-006"}},{"id":"display-contents-alignment-002__1__0__0-008","name":"display-contents-alignment-002__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"JustifySelf","data":{"type":"auto"}}],"slot":{"parent":"display-contents-alignment-002__1__0-007"}}]}"""
    }
}
