package com.styleconverter.runtime.page

// Wave 60, round 8 (lane android): letters of a face, readings, the direction of a member, the trimmed box and the first baseline.
// Every document is a sample of the property gallery as the converter writes it; each test was seen failing without its rule.

import androidx.compose.ui.text.font.FontSynthesis
import com.styleconverter.runtime.typography.FontVariantApplier
import com.styleconverter.runtime.typography.TypographyExtractor
import com.styleconverter.runtime.typography.inline.InlineSpanRing
import com.styleconverter.runtime.typography.inline.LinePieces
import com.styleconverter.runtime.typography.inline.MemberBidi
import com.styleconverter.runtime.typography.ruby.RubyPairs
import com.styleconverter.runtime.typography.wrapping.AutoSpace
import com.styleconverter.runtime.typography.wrapping.TextBoxTrim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SampleLettersTest {

    private fun root(doc: String) = PageExcerpts.root(doc)
    private fun pairs(doc: String) = root(doc).properties.map { it.type to it.data }

    /** css-fonts-4: `font-variation-settings: "wght" 900` is the weight. */
    @Test fun theWeightAxisIsTheWeight() = assertEquals("900", root(axis).properties.last { it.type == "FontWeight" }.data.toString())

    /** css-fonts-4 §2.8: `none` forbids the slant or the weight that the face does not have, and nothing else. */
    @Test fun nothingIsMadeUp() {
        assertEquals(FontSynthesis.Weight, TypographyExtractor.extractFontSynthesisConfig(pairs(slant)).allowed)
        assertEquals(FontSynthesis.Style, TypographyExtractor.extractFontSynthesisConfig(pairs(weight)).allowed)
        assertFalse(TypographyExtractor.extractFontSynthesisConfig(pairs(caps)).smallCaps)
    }

    /** css-fonts-4: features come as `font-feature-settings`, and a member of a line has them as well (`font-variant-position`). */
    @Test fun featuresAreRead() {
        assertEquals("\"smcp\" 1", FontVariantApplier.buildFontFeatureSettings(TypographyExtractor.extractFontVariantConfig(pairs(feature))))
        val note = root(position)
        val admitted = InlineSpanRing.admit("span", note.children!!.single().properties, note.properties, foldOwned = true)
        assertEquals("\"sups\" 1", (admitted as InlineSpanRing.Admission.Admitted).style.own.features)
    }

    /** css-ruby-1 §4.1, §4.3: a `<ruby>` as it is written is one line; its reading may begin at the start or stand under. */
    @Test fun aWrittenRubyIsALine() {
        val first = RubyPairs.resolve(root(start))!!
        assertEquals(listOf(RubyPairs.Pair("Wide base word", "ab")), first.pairs)
        assertTrue(first.start && !first.under)
        assertTrue(RubyPairs.resolve(root(below))!!.under)
        assertEquals(14, RubyPairs.readingDrop(24f, 12f))
        // Among words it is one box of the line.
        val line = root(among)
        val pieces = LinePieces.of(line.runs, line.children, line.properties)!!
        assertEquals(1, pieces.count { it.isAtom })
        assertTrue(RubyPairs.isWritten(pieces.first { it.isAtom }.box!!))
    }

    /** css-writing-modes-4 §2.2: `bidi-override` orders every letter of the member as its direction says. */
    @Test fun anOverrideTurnsTheMember() {
        assertEquals('\u202E', MemberBidi.override(root(override).children!!.single().properties))
        assertNull(MemberBidi.override(root(override).properties))
        val member = root(override).children!!.single()
        val levels = MemberBidi.levels("Code: ABC 123", List(6) { null } + List(7) { member }, false)
        assertEquals(listOf(0, 1, 1, 1), listOf(0, 6, 9, 10).map(levels::getLevelAt))
    }

    /** css-inline-3: `text-box-trim` cuts the line down to the capitals and the baseline. */
    @Test fun theBoxIsTrimmed() {
        assertNotNull(TextBoxTrim.of(root(trimmed).properties, 24f, 48f))
        assertNull(TextBoxTrim.of(root(trimmed).properties.filterNot { it.type == "TextBoxTrim" }, 24f, 48f))
    }

    /** css-inline-3: `baseline-source: first` puts a box of lines on its first one. */
    @Test fun aBoxStandsOnItsFirstLine() {
        assertTrue(LinePieces.standsOnFirstLine(root(source).children!!.single()))
        assertFalse(LinePieces.standsOnFirstLine(root(source)))
    }

    /** css-text-4: `text-autospace: normal` leaves room between an ideograph and a letter or digit; `space-all` trims no bracket. */
    @Test fun roomBetweenTheScripts() {
        val p = root(autospace).properties
        assertEquals(listOf(1, 4, 5, 8), AutoSpace.places(p, "\u65E5\u672CABC\u8A9E123\u6587\u5B57"))
        assertEquals(emptyList<Int>(), AutoSpace.places(emptyList(), "\u65E5A"))
        assertTrue(AutoSpace.keepsSquares(root(squares).properties))
    }

    /** css-writing-modes-4 §9.1: `text-combine-upright: all` sets the digits of a day in the square of one ideograph. */
    @Test fun digitsInOneSquare() {
        val line = com.styleconverter.runtime.core.renderer.VerticalBoxLine.rewrite(root(combined))!!
        val square = line.children!![1]
        assertEquals("31", square._text)
        assertEquals(22.0, PageExcerpts.px(square, "Height")!!, 0.0)
        assertEquals(1f, com.styleconverter.runtime.core.renderer.CombinedUpright.press(2, 11f, 22f), 0f)
        assertEquals(0.8f, com.styleconverter.runtime.core.renderer.CombinedUpright.press(2, 13.75f, 22f), 0.001f)
    }

    /** css-ruby-1: `ruby-align: space-around`, the initial value, spreads kana over a wider base; `start` and a word do not spread. */
    @Test fun aReadingIsSpread() {
        val kana = root(below).children!!.single()._text!!
        assertEquals(3, RubyPairs.letters(kana, false).size)
        assertEquals(listOf(kana), RubyPairs.letters(kana, true))
        assertEquals(listOf("ab"), RubyPairs.letters("ab", false))
        assertEquals(listOf(2, 18, 34), RubyPairs.places(listOf(12, 12, 12), 48, false))
        assertEquals(listOf(8), RubyPairs.places(listOf(20), 36, false))
    }

    private val combined = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-24-with__0__4__0-2233","name":"gallery-24-with__0__4__0","properties":[{"type":"WritingMode","data":"VERTICAL_RL"},{"type":"Height","data":{"type":"length","px":110}},{"type":"FontSize","data":{"px":22,"original":{"type":"length","px":22}}},{"type":"LineHeight","data":{"original":{"type":"length","px":30}}},{"type":"FontFamily","data":["Hiragino Mincho ProN","serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"平成年","meta":{"sourceTag":"p","runs":[{"text":"平成"},{"child":"gallery-24-with__0__4__0__0"},{"text":"年"}]}},
{"id":"gallery-24-with__0__4__0__0-2234","name":"gallery-24-with__0__4__0__0","properties":[{"type":"TextCombineUpright","data":{"type":"all"}}],"slot":{"parent":"gallery-24-with__0__4__0-2233"},"text":"31","meta":{"sourceTag":"span"}}]}
"""
    private val autospace = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-24-with__0__1__0-2227","name":"gallery-24-with__0__1__0","properties":[{"type":"Width","data":{"type":"length","px":158}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["Hiragino Kaku Gothic ProN","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextAutospace","data":["NORMAL"]}],"text":"日本ABC語123文字","meta":{"sourceTag":"p","lang":"ja"}}]}
"""
    private val squares = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-25-with__0__9__0-2304","name":"gallery-25-with__0__9__0","properties":[{"type":"Width","data":{"type":"length","px":158}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["Hiragino Kaku Gothic ProN","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"TextSpacingTrim","data":"SPACE_ALL"}],"text":"「あ」「い」。（う）","meta":{"sourceTag":"p","lang":"ja"}}]}
"""
    private val axis = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-22-with__0__7__0-2096","name":"gallery-22-with__0__7__0","properties":[{"type":"Width","data":{"type":"length","px":158}},{"type":"FontSize","data":{"px":18,"original":{"type":"length","px":18}}},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["system-ui","sans-serif"]},{"type":"FontVariationSettings","data":{"type":"variations","variations":[{"axis":"wght","value":900}]}},{"type":"Position","data":"STATIC"},{"type":"Height","data":{"type":"length","px":24}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Variable weight","meta":{"sourceTag":"p"}}]}
"""
    private val slant = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-21-with__0__12__0-2044","name":"gallery-21-with__0__12__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":22}}},{"type":"FontFamily","data":["Monaco","monospace"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"FontStyle","data":"italic"},{"type":"FontSynthesisStyle","data":"NONE"}],"text":"No fake italic","meta":{"sourceTag":"p"}}]}
"""
    private val weight = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-21-with__0__13__0-2046","name":"gallery-21-with__0__13__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":18,"original":{"type":"length","px":18}}},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["Monaco","monospace"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"FontWeight","data":700},{"type":"FontSynthesisWeight","data":"NONE"}],"text":"No fake bold","meta":{"sourceTag":"p"}}]}
"""
    private val caps = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-21-with__0__11__0-2042","name":"gallery-21-with__0__11__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":22}}},{"type":"FontFamily","data":["Monaco","monospace"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"FontVariantCaps","data":"SMALL_CAPS"},{"type":"FontSynthesisSmallCaps","data":"NONE"}],"text":"Small Caps Test","meta":{"sourceTag":"p"}}]}
"""
    private val feature = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-21-with__0__3__0-2026","name":"gallery-21-with__0__3__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":24}}},{"type":"FontFamily","data":["Avenir Next","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"FontFeatureSettings","data":{"type":"features","features":[{"tag":"smcp"}]}}],"text":"Small capitals here","meta":{"sourceTag":"p"}}]}
"""
    private val position = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-22-with__0__6__0-2093","name":"gallery-22-with__0__6__0","properties":[{"type":"Width","data":{"type":"length","px":140}},{"type":"FontSize","data":{"px":20,"original":{"type":"length","px":20}}},{"type":"LineHeight","data":{"original":{"type":"length","px":30}}},{"type":"FontFamily","data":["Avenir Next","sans-serif"]},{"type":"Position","data":"STATIC"},{"type":"Height","data":{"type":"length","px":30}},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"BLOCK"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"text":"Note ends","meta":{"sourceTag":"p","runs":[{"text":"Note"},{"child":"gallery-22-with__0__6__0__0"},{"text":" ends"}]}},
{"id":"gallery-22-with__0__6__0__0-2094","name":"gallery-22-with__0__6__0__0","properties":[{"type":"FontVariantPosition","data":"SUPER"},{"type":"Position","data":"STATIC"},{"type":"BoxSizing","data":"CONTENT_BOX"},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"BorderTopWidth","data":{"px":0}},{"type":"BorderRightWidth","data":{"px":0}},{"type":"BorderBottomWidth","data":{"px":0}},{"type":"BorderLeftWidth","data":{"px":0}},{"type":"BorderTopStyle","data":"NONE"},{"type":"BorderRightStyle","data":"NONE"},{"type":"BorderBottomStyle","data":"NONE"},{"type":"BorderLeftStyle","data":"NONE"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":{"r":0,"g":0,"b":0}}},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":{"r":0,"g":0,"b":0,"a":0}}},{"type":"Display","data":"INLINE"},{"type":"OverflowX","data":"VISIBLE"},{"type":"OverflowY","data":"VISIBLE"}],"slot":{"parent":"gallery-22-with__0__6__0-2093"},"text":"123","meta":{"sourceTag":"span"}}]}
"""
    private val among = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-23-with__0__7__0-2176","name":"gallery-23-with__0__7__0","properties":[{"type":"Width","data":{"type":"length","px":155}},{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":40}}},{"type":"FontFamily","data":["Hiragino Kaku Gothic ProN","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"これはですね","meta":{"sourceTag":"p","runs":[{"text":"これは"},{"child":"gallery-23-with__0__7__0__0"},{"text":"ですね"}]}},
{"id":"gallery-23-with__0__7__0__0-2177","name":"gallery-23-with__0__7__0__0","properties":[{"type":"RubyOverhang","data":"NONE"}],"slot":{"parent":"gallery-23-with__0__7__0-2176"},"text":"字","meta":{"sourceTag":"ruby","runs":[{"text":"字"},{"child":"gallery-23-with__0__7__0__0__0"}]}},
{"id":"gallery-23-with__0__7__0__0__0-2178","name":"gallery-23-with__0__7__0__0__0","properties":[],"slot":{"parent":"gallery-23-with__0__7__0__0-2177"},"text":"ながいよみかた","meta":{"sourceTag":"rt"}}]}
"""
    private val start = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-23-with__0__6__0-2173","name":"gallery-23-with__0__6__0","properties":[{"type":"FontSize","data":{"px":16,"original":{"type":"length","px":16}}},{"type":"LineHeight","data":{"original":{"type":"length","px":40}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"RubyAlign","data":"START"}],"text":"Wide base word","meta":{"sourceTag":"ruby","runs":[{"text":"Wide base word"},{"child":"gallery-23-with__0__6__0__0"}]}},
{"id":"gallery-23-with__0__6__0__0-2174","name":"gallery-23-with__0__6__0__0","properties":[],"slot":{"parent":"gallery-23-with__0__6__0-2173"},"text":"ab","meta":{"sourceTag":"rt"}}]}
"""
    private val below = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-23-with__0__8__0-2180","name":"gallery-23-with__0__8__0","properties":[{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"original":{"type":"length","px":56}}},{"type":"FontFamily","data":["Hiragino Kaku Gothic ProN","sans-serif"]},{"type":"RubyPosition","data":{"type":"under"}}],"text":"漢字","meta":{"sourceTag":"ruby","runs":[{"text":"漢字"},{"child":"gallery-23-with__0__8__0__0"}]}},
{"id":"gallery-23-with__0__8__0__0-2181","name":"gallery-23-with__0__8__0__0","properties":[],"slot":{"parent":"gallery-23-with__0__8__0-2180"},"text":"かんじ","meta":{"sourceTag":"rt"}}]}
"""
    private val override = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-26-with__0__5__0-2371","name":"gallery-26-with__0__5__0","properties":[{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}}],"text":"Code:","meta":{"sourceTag":"p","runs":[{"text":"Code: "},{"child":"gallery-26-with__0__5__0__0"}]}},
{"id":"gallery-26-with__0__5__0__0-2372","name":"gallery-26-with__0__5__0__0","properties":[{"type":"Direction","data":"RTL"},{"type":"UnicodeBidi","data":"BIDI_OVERRIDE"}],"slot":{"parent":"gallery-26-with__0__5__0-2371"},"text":"ABC 123","meta":{"sourceTag":"span"}}]}
"""
    private val trimmed = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-24-with__0__2__0-2229","name":"gallery-24-with__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"original":{"type":"length","px":48}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"BackgroundColor","data":{"srgb":{"r":0.8,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#cde"}},{"type":"TextBoxTrim","data":"TRIM_BOTH"},{"type":"TextBoxEdge","data":{"over":"CAP","under":"ALPHABETIC"}}],"text":"HELLO Type","meta":{"sourceTag":"p"}}]}
"""
    private val source = """
{"irVersion":2,"minReaderVersion":2,"components":[
{"id":"gallery-20-with__0__13__0-1982","name":"gallery-20-with__0__13__0","properties":[{"type":"Width","data":{"type":"length","px":150}},{"type":"FontSize","data":{"px":13,"original":{"type":"length","px":13}}},{"type":"LineHeight","data":{"original":{"type":"length","px":18}}},{"type":"FontFamily","data":["Arial","sans-serif"]},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"PaddingTop","data":{"px":20}}],"text":"Label","meta":{"runs":[{"text":"Label "},{"child":"gallery-20-with__0__13__0__0"}]}},
{"id":"gallery-20-with__0__13__0__0-1983","name":"gallery-20-with__0__13__0__0","properties":[{"type":"Display","data":"INLINE_BLOCK"},{"type":"BackgroundColor","data":{"srgb":{"r":0.8666666666666667,"g":0.8666666666666667,"b":0.9333333333333333},"original":"#dde"}},{"type":"BaselineSource","data":"FIRST"}],"slot":{"parent":"gallery-20-with__0__13__0-1982"},"text":"First lineSecond line","meta":{"sourceTag":"span","runs":[{"text":"First line"},{"child":"gallery-20-with__0__13__0__0__0"},{"text":"Second line"}]}},
{"id":"gallery-20-with__0__13__0__0__0-1984","name":"gallery-20-with__0__13__0__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"gallery-20-with__0__13__0__0-1983"},"meta":{"sourceTag":"br","role":"line-break"}}]}
"""
}
