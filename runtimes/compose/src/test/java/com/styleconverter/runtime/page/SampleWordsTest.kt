package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): breaks, the last line, underlines and marks.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import com.styleconverter.runtime.typography.EmphasisMark
import com.styleconverter.runtime.typography.TextEmphasisStyle
import com.styleconverter.runtime.typography.TextStyleApplier
import com.styleconverter.runtime.typography.UnderlineOffset
import com.styleconverter.runtime.typography.wrapping.ClampedRunLines
import com.styleconverter.runtime.typography.wrapping.DrawnLineClamp
import com.styleconverter.runtime.typography.wrapping.LastLineAlign
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleWordsTest {

    private fun root(doc: String) = PageExcerpts.root(doc)

    private fun word(doc: String, type: String) = root(doc).properties.lastOrNull { it.type == type }?.data?.toString()?.trim('"')

    /** css-text-3 §5.5: `word-wrap` is the old name of `overflow-wrap`; css-break-3 §3.4: `page-break-inside` of `break-inside`. */
    @Test fun oldNamesAreRead() {
        assertEquals("BREAK_WORD", word(oldName, "OverflowWrap")?.uppercase()?.replace('-', '_'))
        assertTrue(TextStyleApplier.extractTextWrapConfig(root(oldName).properties).allowMidWordBreak)
        assertTrue(root(page).children!!.any { c -> c.properties.any { it.type == "BreakInside" && it.data.toString() == "\"AVOID\"" } })
    }

    /** css-text-3 §5.3: `line-break: anywhere` breaks between any two letters. */
    @Test fun anywhereBreaksEveryWord() = assertEquals("BREAK_ALL", word(anywhere, "WordBreak"))

    /** css-text-3 §6.3: `text-align-last`; §6.4: `text-justify: inter-character` shares the room among the letters. */
    @Test fun theLastLineHasItsOwnSide() {
        assertNotNull(LastLineAlign.of(root(lastCentred).properties))
        val growth = LastLineAlign.of(root(letters).properties)!!.growth(LastLineAlign.Lines(listOf("abcde ", "end"), setOf(1)), 100f, true) { it.trim().length * 10f }
        assertTrue(growth[0] > 0f)
        assertEquals(0f, growth[1], 0f)
        assertNull(LastLineAlign.of(root(oldName).properties))
    }

    /** css-text-decor-4 §2.6: `under` puts the line below the descenders. */
    @Test fun anUnderlineUnderTheText() {
        assertTrue(UnderlineOffset.underPx(root(under).properties, 22f)!! >= 5f)
        assertNull(UnderlineOffset.underPx(root(oldName).properties, 22f))
    }

    /** css-text-decor-3 §3.1: dots, circles and triangles are drawn; a sesame is a letter. */
    @Test fun marksThatAreShapes() {
        assertTrue(EmphasisMark.isShape(TextEmphasisStyle.OPEN_TRIANGLE))
        assertTrue(EmphasisMark.isShape(TextEmphasisStyle.FILLED_CIRCLE))
        assertFalse(EmphasisMark.isShape(TextEmphasisStyle.FILLED_SESAME))
        assertNull(EmphasisMark.letter(root(triangle).properties.map { it.type to it.data }, TextEmphasisStyle.OPEN_TRIANGLE))
    }

    /** `-webkit-line-clamp` cuts the last line between two letters; `line-clamp` at a space (css-overflow-4 §4.2). */
    @Test fun theOlderClampCutsLetters() {
        val p = root(clamped).properties
        assertTrue(DrawnLineClamp.cutsLetters(p))
        fun last(letters: Boolean) = ClampedRunLines.lines("aaa bbb ccc ddd eee", 70f, DrawnLineClamp.cap(p), wraps = true, midWordBreak = false,
            preservesSpaces = false, dictionary = false, hyphenChar = "-", letters = letters) { it.length * 10f }!!.last()
        assertEquals("ccc dd\u2026", last(true))
        assertEquals("ccc\u2026", last(false))
    }

    private val clamped = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-23-with__0__2__0-2158","name":"gallery-23-with__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":120}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Display","data":"FLEX"},{"type":"BoxOrient","data":"VERTICAL"},{"type":"OverflowX","data":"HIDDEN"},{"type":"OverflowY","data":"HIDDEN"},{"type":"LineClamp","data":{"type":"lines","count":2}}],"text":"This paragraph is long enough to need four or five lines of text in such a narrow box.","meta":{"sourceTag":"p"}}]}
"""
    private val oldName = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-27-with__0__2__0-2449","name":"gallery-27-with__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":90}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.6,"g":0.6,"b":0.6},"original":"#999"}},{"type":"WordWrap","data":"BREAK_WORD"}],"text":"Code Pneumonoultramicroscopic","meta":{"sourceTag":"p"}}]}
"""
    private val page = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-30-with__0__9__0-3105","name":"gallery-30-with__0__9__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"Height","data":{"type":"length","px":64}},{"type":"ColumnCount","data":2},{"type":"ColumnFill","data":"AUTO"},{"type":"ColumnGap","data":{"type":"length","px":14}},{"type":"Orphans","data":1},{"type":"Widows","data":1},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":16}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}]},
{"id":"gallery-30-with__0__9__0__0-3106","name":"gallery-30-with__0__9__0__0","properties":[],"slot":{"parent":"gallery-30-with__0__9__0-3105"},"text":"OneTwoThree","meta":{"runs":[{"text":"One"},{"child":"gallery-30-with__0__9__0__0__0"},{"text":"Two"},{"child":"gallery-30-with__0__9__0__0__1"},{"text":"Three"}]}},
{"id":"gallery-30-with__0__9__0__0__0-3107","name":"gallery-30-with__0__9__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__9__0__0-3106"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__9__0__0__1-3108","name":"gallery-30-with__0__9__0__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__9__0__0-3106"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__9__0__1-3109","name":"gallery-30-with__0__9__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.9921568627450981,"g":0.9019607843137255,"b":0.5411764705882353},"original":"#fde68a"}},{"type":"PageBreakInside","data":{"type":"avoid"}}],"slot":{"parent":"gallery-30-with__0__9__0-3105"},"text":"CharlieDeltaEcho","meta":{"runs":[{"text":"Charlie"},{"child":"gallery-30-with__0__9__0__1__0"},{"text":"Delta"},{"child":"gallery-30-with__0__9__0__1__1"},{"text":"Echo"}]}},
{"id":"gallery-30-with__0__9__0__1__0-3110","name":"gallery-30-with__0__9__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__9__0__1-3109"},"meta":{"sourceTag":"br","role":"line-break"}},
{"id":"gallery-30-with__0__9__0__1__1-3111","name":"gallery-30-with__0__9__0__1__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-30-with__0__9__0__1-3109"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""
    private val anywhere = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-23-with__0__1__0-2156","name":"gallery-23-with__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":70}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.8,"g":0.8,"b":0.8},"original":"#ccc"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.8,"g":0.8,"b":0.8},"original":"#ccc"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.8,"g":0.8,"b":0.8},"original":"#ccc"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.8,"g":0.8,"b":0.8},"original":"#ccc"}},{"type":"LineBreak","data":"ANYWHERE"}],"text":"Some wonderful reasonable words","meta":{"sourceTag":"p"}}]}
"""
    private val lastCentred = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-23-with__0__13__0-2191","name":"gallery-23-with__0__13__0","properties":[{"type":"Width","data":{"type":"length","px":140}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextAlign","data":"JUSTIFY"},{"type":"TextAlignLast","data":"CENTER"}],"text":"Short lines of sample text that wrap onto more lines.","meta":{"sourceTag":"p"}}]}
"""
    private val letters = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-25-with__0__4__0-2294","name":"gallery-25-with__0__4__0","properties":[{"type":"Width","data":{"type":"length","px":110}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextAlign","data":"JUSTIFY"},{"type":"TextJustify","data":"INTER_CHARACTER"}],"text":"Wide gaps appear between words here now.","meta":{"sourceTag":"p"}}]}
"""
    private val under = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-26-with__0__0__0-2361","name":"gallery-26-with__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":22,"original":{"type":"length","px":22}}},{"type":"LineHeight","data":{"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextDecorationLine","data":["UNDERLINE"]},{"type":"TextUnderlinePosition","data":["UNDER"]}],"text":"gypsy jumping","meta":{"sourceTag":"p"}}]}
"""
    private val triangle = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-25-with__0__2__0-2290","name":"gallery-25-with__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":140}},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"original":{"type":"length","px":40}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextEmphasisStyle","data":{"type":"open-triangle"}}],"text":"Stress this","meta":{"sourceTag":"p"}}]}
"""
}
