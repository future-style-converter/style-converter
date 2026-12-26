// Wave 58 (lane L10) — line members with side space, a declared
// `vertical-align` or `unicode-bidi`. The documents are the wave57-final wire
// of css-text/boundary-shaping/boundary-shaping-002 to -005 and -008 (the
// line block and its members, verbatim).
package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberBoxFoldTest {

    /** The line block of [doc], decoded and composed as production does. */
    private fun host(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** Resolve the runs plan and fold, as the renderer's seam does. */
    private fun fold(host: IRComponent) = InlineRunFold.fold(
        entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
        children = host.children!!, hostProperties = host.properties, hostEffectiveLang = host.lang,
    )

    private fun folded(doc: String) = fold(host(doc)) as InlineRunFold.Outcome.Folded

    /** The host with [type] added to its first member. */
    private fun withMember(doc: String, type: String, json: String): IRComponent {
        val h = host(doc)
        val kids = h.children!!
        val first = kids[0].copy(properties = kids[0].properties + IRProperty(type, Json.parseToJsonElement(json)))
        return h.copy(children = listOf(first) + kids.drop(1))
    }

    private val mark = InlineAtomRing.MARKER

    @Test
    fun `left padding is one transparent strip before the letter`() {
        val f = folded(PADDING_003)
        assertEquals("of${mark}fice", f.text)
        assertEquals(listOf(10f), f.atoms.map { it.spec.left.widthPx })
        assertEquals(0f, (f.atoms[0].spec.left.paint as InlineAtomRing.Paint.Concrete).a)
    }

    @Test
    fun `right margin is one strip after the letter`() {
        val f = folded(MARGIN_004)
        assertEquals("off${mark}ice", f.text)
        assertEquals(listOf(10f), f.atoms.map { it.spec.left.widthPx })
    }

    @Test
    fun `a transparent right border keeps its width`() {
        val f = folded(BORDER_005)
        assertEquals("off${mark}ice", f.text)
        assertEquals(listOf(10f), f.atoms.map { it.spec.left.widthPx })
    }

    @Test
    fun `a length raises the letter by its own font size`() {
        val f = folded(RAISED_002)
        assertEquals("office", f.text)
        val shift = f.spans.single().style.shift!!
        assertEquals(2 to 3, f.spans.single().start to f.spans.single().end)
        // 1em of a member without a size of its own: one paragraph size.
        assertEquals(36f, InlineSpanRing.shiftPx(shift, 36f), 0f)
    }

    @Test
    fun `isolate folds in a left-to-right line only`() {
        // Shaping stops at both edges of the isolate (css-text-3 §7.3): the
        // non-joiners keep "ffi" from becoming one ligature.
        assertEquals("of\u200Cf\u200Cice", folded(ISOLATE_008).text)
        // A Hebrew letter in the line: isolation matters, the fold refuses.
        val h = host(ISOLATE_008)
        val rtl = h.copy(children = listOf(h.children!![0].copy(_text = "\u05D0")))
        assertEquals(InlineRunFold.Outcome.Bailed("member-unicode-bidi-rtl"), fold(rtl))
    }

    @Test
    fun `what cannot be a strip or a shift still refuses`() {
        for ((type, json, reason) in listOf(
            Triple("MarginLeft", """{"px":-4}""", "member-prop:MarginLeft-unresolved"),
            Triple("PaddingRight", """{"original":{"v":1,"u":"EM"}}""", "member-prop:PaddingRight-unresolved"),
            Triple("VerticalAlign", """{"type":"keyword","value":"TOP"}""", "member-prop:VerticalAlign"),
            Triple("UnicodeBidi", "\"BIDI_OVERRIDE\"", "member-prop:UnicodeBidi"),
        )) {
            assertEquals(type, InlineRunFold.Outcome.Bailed(reason), fold(withMember(ISOLATE_008, type, json)))
        }
        // Top padding behind a painted box grows the paint: refused, named.
        val painted = withMember(PADDING_003, "BackgroundColor", """{"srgb":{"r":1,"g":0,"b":0,"a":1}}""")
        val grown = painted.copy(children = listOf(painted.children!![0].let {
            it.copy(properties = it.properties + IRProperty("PaddingTop", Json.parseToJsonElement("""{"px":4}""")))
        }))
        assertEquals(InlineRunFold.Outcome.Bailed("member-prop:PaddingTop-painted"), fold(grown))
        // A right-to-left line: the left side is not the leading side.
        val h = host(PADDING_003)
        val rtl = h.copy(properties = h.properties + IRProperty("Direction", Json.parseToJsonElement("\"RTL\"")))
        assertEquals(InlineRunFold.Outcome.Bailed("member-spacing-rtl"), fold(rtl))
    }

    @Test
    fun `a bordered member in a right-to-left line folds without strips`() {
        // It folded before wave 58 with the border a stated loss; the strip
        // rule must not turn that into a refusal.
        val h = host(BORDER_005)
        val rtl = h.copy(properties = h.properties + IRProperty("Direction", Json.parseToJsonElement("\"RTL\"")))
        val f = fold(rtl) as InlineRunFold.Outcome.Folded
        assertEquals("office", f.text)
        assertTrue(f.atoms.isEmpty())
    }

    @Test
    fun `padding behind a background is painted with it`() {
        val f = fold(withMember(PADDING_003, "BackgroundColor", """{"srgb":{"r":1,"g":0,"b":0,"a":1}}""")) as InlineRunFold.Outcome.Folded
        val paint = f.atoms.single().spec.left.paint as InlineAtomRing.Paint.Concrete
        assertEquals(listOf(1f, 0f, 0f, 1f), listOf(paint.r, paint.g, paint.b, paint.a))
        // Top and bottom margins never move an inline box (CSS 2.1 §8.3).
        assertTrue(fold(withMember(PADDING_003, "MarginTop", """{"px":20}""")) is InlineRunFold.Outcome.Folded)
    }

    private companion object {
        const val RAISED_002 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-002__1-163","name":"wpt__css-text__boundary-shaping__boundary-shaping-002__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-002__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-002__0-164","name":"boundary-shaping__boundary-shaping-002__0","properties":[{"type":"VerticalAlign","data":{"type":"length","original":{"v":1,"u":"EM"}}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-002__1-163"},"text":"f","meta":{"sourceTag":"span"}}]}"""
        const val PADDING_003 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-003__1-166","name":"wpt__css-text__boundary-shaping__boundary-shaping-003__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-003__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-003__0-167","name":"boundary-shaping__boundary-shaping-003__0","properties":[{"type":"PaddingLeft","data":{"px":10}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-003__1-166"},"text":"f","meta":{"sourceTag":"span"}}]}"""
        const val MARGIN_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-004__1-169","name":"wpt__css-text__boundary-shaping__boundary-shaping-004__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-004__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-004__0-170","name":"boundary-shaping__boundary-shaping-004__0","properties":[{"type":"MarginRight","data":{"px":10}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-004__1-169"},"text":"f","meta":{"sourceTag":"span"}}]}"""
        const val BORDER_005 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-005__1-172","name":"wpt__css-text__boundary-shaping__boundary-shaping-005__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-005__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-005__0-173","name":"boundary-shaping__boundary-shaping-005__0","properties":[{"type":"BorderRightWidth","data":{"px":10}},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-005__1-172"},"text":"f","meta":{"sourceTag":"span"}}]}"""
        const val ISOLATE_008 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-008__1-187","name":"wpt__css-text__boundary-shaping__boundary-shaping-008__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-008__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-008__0-188","name":"boundary-shaping__boundary-shaping-008__0","properties":[{"type":"UnicodeBidi","data":"ISOLATE"}],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-008__1-187"},"text":"f","meta":{"sourceTag":"span"}}]}"""
    }
}
