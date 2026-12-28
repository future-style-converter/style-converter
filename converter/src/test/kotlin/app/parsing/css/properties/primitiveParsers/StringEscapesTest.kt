package app.parsing.css.properties.primitiveParsers

// Wave 60: an escape in a string means the same character in every property that takes one (css-syntax-3 §4.3.7).
// `quotes: "\00ab" "\00bb"`, the usual way to write guillemets in a style sheet, came out as "00ab"; each property had
// a small unescaper of its own, or none.

import app.irmodels.IRProperty
import app.parsing.css.properties.longhands.content.ContentPropertyParser
import app.parsing.css.properties.longhands.layout.grid.GridTemplateAreasPropertyParser
import app.parsing.css.properties.longhands.lists.ListStyleTypePropertyParser
import app.parsing.css.properties.longhands.lists.QuotesPropertyParser
import app.parsing.css.properties.longhands.typography.FontFamilyPropertyParser
import app.parsing.css.properties.longhands.typography.FontFeatureSettingsPropertyParser
import app.parsing.css.properties.longhands.typography.TextEmphasisPropertyParser
import app.parsing.css.properties.longhands.typography.TextEmphasisStylePropertyParser
import app.parsing.css.properties.longhands.typography.TextOverflowPropertyParser
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class StringEscapesTest {
    private fun wire(property: IRProperty?) = property.toString()

    @Test
    fun `an escape is its character in every property that takes a string`() {
        assertContains(wire(QuotesPropertyParser.parse("\"\\00ab\" \"\\00bb\" '\\2039' '\\203a'")), "«")
        assertContains(wire(QuotesPropertyParser.parse("\"\\00ab\" \"\\00bb\" '\\2039' '\\203a'")), "›")
        assertContains(wire(ContentPropertyParser.parse("\" \\2192\"")), " \u2192")
        assertContains(wire(ListStyleTypePropertyParser.parse("\"\\2013  \"")), "\u2013 ")
        assertContains(wire(TextOverflowPropertyParser.parse("\"\\2026\"")), "\u2026")
        assertContains(wire(TextEmphasisStylePropertyParser.parse("\"\\2605\"")), "\u2605")
        assertContains(wire(FontFamilyPropertyParser.parse("\"Courier\\20New\"")), "Courier New")
        assertContains(wire(FontFeatureSettingsPropertyParser.parse("\"\\6ciga\"")), "liga")
        assertContains(wire(GridTemplateAreasPropertyParser.parse("\"\\61\\20 b\"")), "a")
    }

    @Test
    fun `an escaped quote does not end the string and a line feed is written with its number`() {
        assertContains(wire(QuotesPropertyParser.parse("\"\\201c\\\"\" \"\\201d\"")), "\u201c\"")
        assertContains(wire(ContentPropertyParser.parse("\"a\\a b\"")), "a\nb")
        assertFalse("\n" in wire(ContentPropertyParser.parse("\"a\\nb\"")))      // `\n` is an escaped letter n in CSS
    }

    @Test
    fun `text-emphasis takes a string or a filling with a shape beside its colour`() {
        val star = wire(TextEmphasisPropertyParser.parse("\"\\2605\" #c00"))
        assertContains(star, "\u2605")
        assertContains(star, "0.8")
        assertEquals(wire(TextEmphasisPropertyParser.parse("open dot red")), wire(TextEmphasisPropertyParser.parse("red dot open")))
        assertContains(wire(TextEmphasisPropertyParser.parse("open dot rgb(200, 0, 0)")), "OpenDot")
        // Without a colour the wire still names both parts (IRPropertySerializer unwraps a property of one field).
        assertContains(wire(TextEmphasisPropertyParser.parse("filled dot")).lowercase(), "currentcolor")
    }
}
