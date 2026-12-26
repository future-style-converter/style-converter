package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 — `overflow: auto` and `scroll` mean `visible` on a table (CSS 2.1
 * errata s.11.1.1b). The tables are CSS2/css21-errata/s-11-1-1b-003's and
 * -008's, verbatim. Swift twin: TableOverflowTests, which also draws the page.
 */
class TableOverflowTest {

    private fun kept(json: String) = TableOverflow.resolve(
        IRDocumentDecoder.decode("""{"irVersion":2,"minReaderVersion":2,"components":[$json]}""").components.first()
    ).properties.map { it.type }.filter { it.startsWith("Overflow") }

    @Test
    fun `only scrolling on table parts is dropped`() {
        assertEquals(emptyList<String>(), kept(TABLE_003))
        // `hidden` does apply to a table.
        assertEquals(listOf("OverflowX", "OverflowY"), kept(TABLE_008))
        assertEquals(listOf("OverflowX", "OverflowY"), kept(TABLE_003.replace("\"table\"", "\"div\"")))
    }

    /** The renderer needs a device to run; pin that it asks. */
    @Test
    fun `the renderer resolves every component`() {
        assertTrue("TableOverflow.resolve(ContentsUnboxing.resolve(component))" in
            File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText())
    }

    private companion object {
        const val TABLE_003 = """{"id":"wpt__css2__css21-errata__s-11-1-1b-003__1-141","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__1","properties":[{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}}"""
        const val TABLE_008 = """{"id":"wpt__css2__css21-errata__s-11-1-1b-008__1-162","name":"wpt__CSS2__css21-errata__s-11-1-1b-008__1","properties":[{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"BorderSpacing","data":{"type":"single","px":0}},{"type":"TableLayout","data":"FIXED"}],"meta":{"sourceTag":"table"}}"""
    }
}
