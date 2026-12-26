package com.styleconverter.runtime.columns

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.CorpusTree
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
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

    @Test
    fun `D3 a rule without a colour has the text colour, without a width three pixels`() {
        val blue = property("Color", """{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}""")
        val green = property("ColumnRuleColor", """{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}""")
        assertEquals(Color.Blue, config(listOf(blue)).ruleColor)
        assertEquals(Color.Green, config(listOf(green, blue)).ruleColor)
        assertEquals(Color.Blue, config(listOf(blue, property("ColumnRuleColor", "\"currentcolor\""))).ruleColor)
        // A rule with a style alone is 3px wide; without a style there is none.
        assertEquals(3.dp, config(listOf(property("ColumnRuleStyle", "\"SOLID\""))).ruleWidth)
        assertNull(config(listOf(blue)).ruleWidth)
        // Neither: the layout paints the initial text colour, black.
        assertNull(config(emptyList()).ruleColor)
    }

    /**
     * Wave 58 (L40): the box of attachment-local-positioning-5 with the two
     * declarations a read-back writes. Seen failing with "is it declared" as the
     * question: the box became one column, which cut its absolute child.
     */
    @Test
    fun `D4 the initial values make no columns`() {
        val box = CorpusTree.parents("css-backgrounds", "background-attachment-local__attachment-local-positioning-5").first()
        val auto = listOf(property("ColumnCount", "\"auto\""), property("ColumnWidth", "\"auto\""))
        fun type(more: List<IRProperty>) = ComponentRenderer.extractDisplayConfig(box.properties + more).type
        assertEquals(ComponentRenderer.DisplayType.BLOCK, type(auto))
        assertEquals(ComponentRenderer.DisplayType.MULTI_COLUMN, type(listOf(auto[0], property("ColumnWidth", """{"px":50}"""))))
        assertEquals(ComponentRenderer.DisplayType.MULTI_COLUMN, type(listOf(property("ColumnCount", "2.0"), auto[1])))
        assertEquals(ComponentRenderer.DisplayType.MULTI_COLUMN, type(auto + property("ColumnHeight", """{"px":50}""")))
    }
}
