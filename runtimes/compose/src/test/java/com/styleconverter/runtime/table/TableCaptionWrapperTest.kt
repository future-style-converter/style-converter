package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 57 lane L11 (U3) — pins for [TableCaptionWrapper] on the wave57-open
 * per-test IR of four pages with a `<caption>` (verbatim). CSS 2.1 §17.4: the
 * table's overflow clip, spacing band and box belong to the grid, its position
 * and margins to the wrapper. The Swift twin, TableCaptionWrapperRasterTests,
 * renders the same documents.
 */
class TableCaptionWrapperTest {

    /** Decode + slot-compose exactly as the harness does; the first root. */
    private fun root(componentsJson: String): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(
            """{"irVersion":2,"minReaderVersion":2,"components":[$componentsJson]}""")).first()

    /** CSS2/css21-errata/s-11-1-1b-001 — a clipped table, an empty caption with a 10 px margin. */
    private val topCaption = """
        {"id":"wpt__css2__css21-errata__s-11-1-1b-001__1-129","name":"wpt__CSS2__css21-errata__s-11-1-1b-001__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"css21-errata__s-11-1-1b-001__1__0-130","name":"css21-errata__s-11-1-1b-001__1__0","properties":[{"type":"MarginBottom","data":{"px":10}}],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-001__1-129"},"meta":{"sourceTag":"caption","role":"ws-after"}},
        {"id":"css21-errata__s-11-1-1b-001__1__1-131","name":"css21-errata__s-11-1-1b-001__1__1","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-001__1-129"},"meta":{"sourceTag":"tr"}},
        {"id":"css21-errata__s-11-1-1b-001__1__1__0-132","name":"css21-errata__s-11-1-1b-001__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-001__1__1-131"},"meta":{"sourceTag":"td"}},
        {"id":"css21-errata__s-11-1-1b-001__1__1__0__0-133","name":"css21-errata__s-11-1-1b-001__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":25}},{"type":"BorderTopWidth","data":{"px":10}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-001__1__1__0-132"}}
    """.trimIndent()

    /** CSS2/css21-errata/s-11-1-1b-002 — the caption stands below. */
    private val bottomCaption = """
        {"id":"wpt__css2__css21-errata__s-11-1-1b-002__1-135","name":"wpt__CSS2__css21-errata__s-11-1-1b-002__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},
        {"id":"css21-errata__s-11-1-1b-002__1__0-136","name":"css21-errata__s-11-1-1b-002__1__0","properties":[{"type":"MarginTop","data":{"px":10}},{"type":"CaptionSide","data":{"type":"bottom"}}],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-002__1-135"},"meta":{"sourceTag":"caption","role":"ws-after"}},
        {"id":"css21-errata__s-11-1-1b-002__1__1-137","name":"css21-errata__s-11-1-1b-002__1__1","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-002__1-135"},"meta":{"sourceTag":"tr"}},
        {"id":"css21-errata__s-11-1-1b-002__1__1__0-138","name":"css21-errata__s-11-1-1b-002__1__1__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-002__1__1-137"},"meta":{"sourceTag":"td"}},
        {"id":"css21-errata__s-11-1-1b-002__1__1__0__0-139","name":"css21-errata__s-11-1-1b-002__1__1__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":25}},{"type":"BorderBottomWidth","data":{"px":10}},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"MarginTop","data":{"px":-15}},{"type":"Position","data":"RELATIVE"},{"type":"Top","data":{"px":15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-002__1__1__0-138"}}
    """.trimIndent()

    /** css-tables/caption-relative-positioning — two tables that hold only a caption. */
    private val captionOnly = """
        {"id":"wpt__css-tables__caption-relative-positioning__1-150","name":"wpt__css-tables__caption-relative-positioning__1","properties":[{"type":"Width","data":{"type":"length","px":100}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}]},
        {"id":"caption-relative-positioning__1__0-151","name":"caption-relative-positioning__1__0","properties":[],"slot":{"parent":"wpt__css-tables__caption-relative-positioning__1-150"},"meta":{"sourceTag":"table","role":"ws-after"}},
        {"id":"caption-relative-positioning__1__0__0-152","name":"caption-relative-positioning__1__0__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":200}},{"type":"Left","data":{"px":-200}},{"type":"CaptionSide","data":{"type":"top"}}],"slot":{"parent":"caption-relative-positioning__1__0-151"},"meta":{"sourceTag":"caption"}},
        {"id":"caption-relative-positioning__1__1-153","name":"caption-relative-positioning__1__1","properties":[],"slot":{"parent":"wpt__css-tables__caption-relative-positioning__1-150"},"meta":{"sourceTag":"table"}},
        {"id":"caption-relative-positioning__1__1__0-154","name":"caption-relative-positioning__1__1__0","properties":[{"type":"Position","data":"RELATIVE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":50}},{"type":"MarginLeft","data":{"px":200}},{"type":"Left","data":{"px":-200}},{"type":"CaptionSide","data":{"type":"bottom"}}],"slot":{"parent":"caption-relative-positioning__1__1-153"},"meta":{"sourceTag":"caption"}}
    """.trimIndent()

    /** CSS2/abspos/table-caption-passes-abspos-up-001 — the TABLE is the containing block. */
    private val positioned = """
        {"id":"wpt__css2__abspos__table-caption-passes-abspos-up-001__2-052","name":"wpt__CSS2__abspos__table-caption-passes-abspos-up-001__2","properties":[{"type":"Position","data":"RELATIVE"}],"meta":{"sourceTag":"table"}},
        {"id":"abspos__table-caption-passes-abspos-up-001__2__0-053","name":"abspos__table-caption-passes-abspos-up-001__2__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}}],"slot":{"parent":"wpt__css2__abspos__table-caption-passes-abspos-up-001__2-052"},"meta":{"sourceTag":"caption"}},
        {"id":"abspos__table-caption-passes-abspos-up-001__2__0__0-054","name":"abspos__table-caption-passes-abspos-up-001__2__0__0","properties":[{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":50}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Position","data":"ABSOLUTE"},{"type":"Left","data":{"px":50}}],"slot":{"parent":"abspos__table-caption-passes-abspos-up-001__2__0-053"}}
    """.trimIndent()

    private fun types(c: IRComponent) = c.properties.map { it.type }

    @Test
    fun `the clip and the spacing go to the grid, the caption stands above it`() {
        val table = root(topCaption)
        val wrapper = TableCaptionWrapper.resolve(table)
        // The outer box keeps the id its parent planned margins for, and is no table.
        assertEquals(table.id, wrapper.id)
        assertEquals(TableBoxTree.Role.NONE, TableBoxTree.roleOf(wrapper, useUaTagDefaults = true))
        // Wave 60: without a width of its own the grid gives it, not the caption (CSS 2.1 §17.4).
        assertEquals(listOf("Width", "Display"), types(wrapper))
        val (caption, grid) = wrapper.children!!
        assertEquals("caption", caption._tag)
        assertEquals("table", grid._tag)
        assertEquals(listOf("OverflowX", "OverflowY", "BorderSpacing"), types(grid))
        // The grid is what the row loop can consume now: with the caption it was not.
        assertEquals(false, TableBoxTree.consumableRowList(table.children, useUaTagDefaults = true))
        assertEquals(true, TableBoxTree.consumableRowList(grid.children, useUaTagDefaults = true))
        // The grid has no caption left, so its own render does not split again.
        assertSame(grid, TableCaptionWrapper.resolve(grid))
    }

    @Test
    fun `caption-side bottom puts the caption after the grid`() {
        val wrapper = TableCaptionWrapper.resolve(root(bottomCaption))
        assertEquals(listOf("table", "caption"), wrapper.children!!.map { it._tag })
    }

    @Test
    fun `a table with nothing but a caption has no grid box`() {
        for (table in root(captionOnly).children!!) {
            assertEquals(listOf("caption"), TableCaptionWrapper.resolve(table).children!!.map { it._tag })
        }
    }

    @Test
    fun `position moves to the wrapper, so the caption's absolute child keeps its containing block`() {
        val wrapper = TableCaptionWrapper.resolve(root(positioned))
        assertEquals(listOf("Position", "Width", "Display"), types(wrapper))
        assertTrue(TableBoxTree.establishesContainingBlock(wrapper))
        assertEquals("caption", wrapper.children!!.single()._tag)
    }

    @Test
    fun `an em font size is applied once and a table without a caption is untouched`() {
        val table = root(topCaption)
        val font = root("""{"id":"t","name":"t","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}}]}""")
        val wrapper = TableCaptionWrapper.resolve(table.copy(properties = table.properties + font.properties))
        assertTrue("FontSize" in types(wrapper))
        assertTrue("FontSize" !in types(wrapper.children!!.last()))
        val plain = table.copy(children = table.children!!.drop(1))
        assertSame(plain, TableCaptionWrapper.resolve(plain))
        // The caption itself is no table.
        assertSame(table.children!![0], TableCaptionWrapper.resolve(table.children!![0]))
    }

    /** The seam is @Composable: a source pin, this module's idiom. */
    @Test
    fun `the renderer splits the table before the collapsed-border rewrite`() {
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        val renderer = File(requireNotNull(dir) { "repo root not found" }, path).readText()
        assertTrue(renderer.contains("com.styleconverter.runtime.table.TableCaptionWrapper.resolve(folded)"))
    }
}
