package com.styleconverter.runtime.typography.ruby

import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Wave 57 (lane L4, unit U5) — the ruby line of css-text-decor/
 * ruby-text-decoration-01, as converted. Twin: RubyPairsTests, which also
 * rasterizes it.
 */
class RubyPairsTest {

    private fun paragraph(doc: String) = SlotComposer.compose(IRDocumentDecoder.decode(doc)).single()

    @Test
    fun `the paragraph is one underlined line of six pairs`() {
        val line = RubyPairs.resolve(paragraph(KEIO))!!
        assertEquals(
            listOf("慶" to "けい", "應" to "おう", "義" to "ぎ", "塾" to "じゅく", "大" to "だい", "学" to "がく"),
            line.pairs.map { it.base to it.reading },
        )
        assertEquals(true, line.underlined)
    }

    @Test
    fun `the ruby box alone is the same line without the block's underline`() {
        val line = RubyPairs.resolve(paragraph(KEIO).children!!.single())!!
        assertEquals(6, line.pairs.size)
        assertEquals(false, line.underlined)
    }

    @Test
    fun `a line the bar cannot draw keeps the old path`() {
        // The same page with an overline instead: not one plain underline.
        assertNull(RubyPairs.resolve(paragraph(KEIO.replace("UNDERLINE", "OVERLINE"))))
        // A page without ruby is not touched at all.
        assertNull(RubyPairs.resolve(paragraph(KEIO.replace("\"RUBY\"", "\"BLOCK\""))))
    }

    @Test
    fun `an ancestor's line does not reach the readings`() {
        // Source pin: the reading is drawn with the received lines emptied (Chrome draws none there).
        val source = java.io.File("src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt").readText()
        val reading = source.substringAfter("            reading = {").substringBefore("readingProperties(")
        assertEquals(true, reading.contains("DecorationPropagation.LocalReceived provides emptyList()"))
    }

    @Test
    fun `the reading has Chrome's size and sits on the base's em box`() {
        // Measured in Chrome: 9px under the default 16px, 8px under a declared one.
        assertEquals(9f, RubyPairs.readingSize(16f, declared = false), 0f)
        assertEquals(8f, RubyPairs.readingSize(16f, declared = true), 0f)
        // Reference picture: base baseline at row 62, reading baseline at row 47.
        assertEquals(15, RubyPairs.readingRise(16f, 9f))
    }

    private companion object {
        const val KEIO = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text-decor__ruby-text-decoration-01__0-003","name":"wpt__css-text-decor__ruby-text-decoration-01__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","original":{"v":3,"u":"EM"}}}},{"type":"TextDecorationLine","data":["UNDERLINE"]}],"meta":{"sourceTag":"p","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0-004","name":"ruby-text-decoration-01__0__0","properties":[{"type":"Display","data":"RUBY"}],"slot":{"parent":"wpt__css-text-decor__ruby-text-decoration-01__0-003"},"meta":{"sourceTag":"ruby","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__0-005","name":"ruby-text-decoration-01__0__0__0","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"慶","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__1-006","name":"ruby-text-decoration-01__0__0__1","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"けい","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__2-007","name":"ruby-text-decoration-01__0__0__2","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"應","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__3-008","name":"ruby-text-decoration-01__0__0__3","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"おう","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__4-009","name":"ruby-text-decoration-01__0__0__4","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"義","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__5-010","name":"ruby-text-decoration-01__0__0__5","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"ぎ","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__6-011","name":"ruby-text-decoration-01__0__0__6","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"塾","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__7-012","name":"ruby-text-decoration-01__0__0__7","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"じゅく","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__8-013","name":"ruby-text-decoration-01__0__0__8","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"大","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__9-014","name":"ruby-text-decoration-01__0__0__9","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"だい","meta":{"sourceTag":"rt","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__10-015","name":"ruby-text-decoration-01__0__0__10","properties":[{"type":"Display","data":"RUBY_BASE"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"学","meta":{"sourceTag":"rb","lang":"ja"}},{"id":"ruby-text-decoration-01__0__0__11-016","name":"ruby-text-decoration-01__0__0__11","properties":[{"type":"Display","data":"RUBY_TEXT"},{"type":"WhiteSpace","data":"NOWRAP"}],"slot":{"parent":"ruby-text-decoration-01__0__0-004"},"text":"がく","meta":{"sourceTag":"rt","lang":"ja"}}]}"""
    }
}
