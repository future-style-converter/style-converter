package com.styleconverter.runtime.columns

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Wave 58 lane L4: `column-*` values as the converter writes them. */
class MultiColumnDeclaredValuesTest {

    /** The repository file [path], from whatever module directory the test runs in. */
    private fun repoFile(path: String): File =
        generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, path) }.first { it.exists() }

    private fun config(properties: List<IRProperty>) =
        MultiColumnExtractor.extractMultiColumnConfig(properties.map { it.type to it.data })

    private fun property(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))

    @Test
    fun `D1 the converter's golden document has its two columns`() {
        val golden = repoFile("schema/conformance/fixtures/v2/column-rows.json").readText()
        // The file says `"data": 2.0`; the WPT documents say `2`.
        assertEquals(2, config(IRDocumentDecoder.decode(golden).components.first().properties).columnCount)
    }

    @Test
    fun `D2 a count is a whole number however it is written`() {
        for (json in listOf("3", "3.0", """{"count":3.0}""", """{"value":3}"""))
            assertEquals(json, 3, config(listOf(property("ColumnCount", json))).columnCount)
        assertNull(config(listOf(property("ColumnCount", "\"auto\""))).columnCount)
        assertNull(config(listOf(property("ColumnCount", "\"many\""))).columnCount)
    }
}
