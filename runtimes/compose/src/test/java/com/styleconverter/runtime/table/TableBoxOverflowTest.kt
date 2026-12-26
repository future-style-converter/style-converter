package com.styleconverter.runtime.table

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wave 58 lane L28 (A1.10) - a table box ignores `overflow: auto | scroll` (CSS 2.1 §11.1.1).
 * Fails when `resolve` returns its input. Swift twin (drawn): TableBoxOverflowTests.
 */
class TableBoxOverflowTest {

    @Test
    fun `the table of s-11-1-1b-003 loses overflow auto and nothing else`() {
        val table = IRDocumentDecoder.decode(DOC).components.first { it._tag == "table" }
        assertEquals(listOf("BorderSpacing"), TableBoxOverflow.resolve(table.properties, "table").map { it.type })
        // The same list on a block container scrolls as before.
        assertSame(table.properties, TableBoxOverflow.resolve(table.properties, "div"))
        assertSame(table.properties, TableBoxOverflow.resolve(table.properties, "td"))
    }

    @Test
    fun `hidden still clips a table`() {
        val hidden = listOf(IRProperty("OverflowX", JsonPrimitive("HIDDEN")), IRProperty("OverflowY", JsonPrimitive("HIDDEN")))
        assertSame(hidden, TableBoxOverflow.resolve(hidden, "table"))
    }

    @Test
    fun `the renderer asks before it styles a box`() {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        val path = "runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt"
        while (dir != null && !File(dir, path).exists()) dir = dir.parentFile
        assertTrue(File(dir, path).readText().contains("TableBoxOverflow.resolve(it, component._tag)"))
    }

    private companion object {
        /** CSS2/css21-errata/s-11-1-1b-003, verbatim from wave57-final. */
        const val DOC = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__css21-errata__s-11-1-1b-003__0-140","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__0","properties":[],"text":"Test passes if there is a black square below.","meta":{"sourceTag":"p","role":"ws-after"}},{"id":"wpt__css2__css21-errata__s-11-1-1b-003__1-141","name":"wpt__CSS2__css21-errata__s-11-1-1b-003__1","properties":[{"type":"OverflowX","data":"AUTO"},{"type":"OverflowY","data":"AUTO"},{"type":"BorderSpacing","data":{"type":"single","px":0}}],"meta":{"sourceTag":"table"}},{"id":"css21-errata__s-11-1-1b-003__1__0-142","name":"css21-errata__s-11-1-1b-003__1__0","properties":[],"slot":{"parent":"wpt__css2__css21-errata__s-11-1-1b-003__1-141"},"meta":{"sourceTag":"tr"}},{"id":"css21-errata__s-11-1-1b-003__1__0__0-143","name":"css21-errata__s-11-1-1b-003__1__0__0","properties":[{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0-142"},"meta":{"sourceTag":"td"}},{"id":"css21-errata__s-11-1-1b-003__1__0__0__0-144","name":"css21-errata__s-11-1-1b-003__1__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":20}},{"type":"Height","data":{"type":"length","px":20}},{"type":"MarginTop","data":{"px":-15}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"slot":{"parent":"css21-errata__s-11-1-1b-003__1__0__0-143"}}]}"""
    }
}
