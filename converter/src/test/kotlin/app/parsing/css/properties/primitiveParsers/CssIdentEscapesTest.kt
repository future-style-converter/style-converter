package app.parsing.css.properties.primitiveParsers

import app.irmodels.properties.typography.FontFamilyProperty
import app.parsing.css.CssPropertyValue
import app.parsing.css.properties.PropertiesParser
import kotlin.test.Test
import kotlin.test.assertEquals

class CssIdentEscapesTest {

    @Test
    fun `an escape in a name is the character it stands for, with the space behind it`() {
        assertEquals("def", CssIdentEscapes.decode("\\64 ef"))
        assertEquals("a / b", CssIdentEscapes.decode("\\61  / \\000062"))
        assertEquals("col1", CssIdentEscapes.decode("col\\31"))
        assertEquals("微软雅黑, Arial", CssIdentEscapes.decode("\\5FAE\\8F6F\\96C5\\9ED1, Arial"))
    }

    @Test
    fun `strings, addresses and what would leave the name stay as written`() {
        for (s in listOf("\"\\61\"", "'it\\'s \\61'", "url(a\\61.png)", "\\31 23", "a\\,b", "10px\\9", "plain"))
            assertEquals(s, CssIdentEscapes.decode(s))
    }

    @Test
    fun `the parser reads a family name written in escapes`() {
        val parsed = PropertiesParser.parse(mapOf("font-family" to CssPropertyValue("\\5FAE\\8F6F, Arial")))
        assertEquals(listOf("微软", "Arial"), (parsed.single() as FontFamilyProperty).families.map { (it as FontFamilyProperty.FontFamily.Named).name })
    }
}
