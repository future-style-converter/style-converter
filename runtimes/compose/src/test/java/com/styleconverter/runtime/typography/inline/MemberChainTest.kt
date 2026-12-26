// Wave 58 (lane L10) — a line member that only wraps another inline box. The
// documents are the wave57-final wire of css-text/boundary-shaping/
// boundary-shaping-006 and -007 (the line block and its members, verbatim).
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

class MemberChainTest {

    /** The line block of [doc], decoded and composed as production does. */
    private fun host(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    /** Resolve the runs plan and fold, as the renderer's seam does. */
    private fun fold(host: IRComponent) = InlineRunFold.fold(
        entries = InlineRunPlan.resolve(host.runs, host.children)!!.entries,
        children = host.children!!, hostProperties = host.properties, hostEffectiveLang = host.lang,
    )

    private fun folded(doc: String) = fold(host(doc)) as InlineRunFold.Outcome.Folded

    private val mark = InlineAtomRing.MARKER

    /** Keeps a strip on the line of the letters it touches. */
    private val wj = MemberSideSpace.JOINER

    @Test
    fun `wrappers hand super down to the letter`() {
        val f = folded(WRAPPED_SUPER_006)
        assertEquals("office", f.text)
        // Blink: parent / 3 + 1, the parent being the paragraph (36px).
        assertEquals(13f, InlineSpanRing.shiftPx(f.spans.single().style.shift!!, 36f), 0f)
        // The keyword does not change the size: only the sup TAG does.
        assertEquals(null, f.spans.single().style.fontSizeEm)
    }


    @Test
    fun `wrappers add their padding and margin up`() {
        val f = folded(WRAPPED_SPACE_007)
        assertEquals("of$wj$mark${wj}f$wj$mark${wj}ice", f.text)
        assertEquals(listOf(10f, 10f), f.atoms.map { it.spec.left.widthPx })
    }


    @Test
    fun `a chain that repeats a type is not one box`() {
        val h = host(WRAPPED_SUPER_006)
        val size = IRProperty("FontSize", Json.parseToJsonElement("""{"px":20}"""))
        val outer = h.children!![0]
        val inner = outer.children!![0]
        val twice = outer.copy(properties = listOf(size), children = listOf(inner.copy(properties = listOf(size))))
        assertEquals(InlineRunFold.Outcome.Bailed("member-chain-repeat:FontSize"), fold(h.copy(children = listOf(twice))))
    }

    @Test
    fun `declarations that meet across levels are not one box`() {
        val h = host(WRAPPED_SUPER_006)
        val outer = h.children!![0]
        val leaf = outer.children!![0].children!![0].children!![0]
        fun prop(type: String, json: String) = IRProperty(type, Json.parseToJsonElement(json))
        // Two levels: [first] on the wrapper, [second] on the box with the letter.
        fun chain(first: List<IRProperty>, second: List<IRProperty>) = h.copy(children = listOf(
            outer.copy(properties = first, children = listOf(leaf.copy(properties = second)))))
        val yellow = prop("BackgroundColor", """{"srgb":{"r":1,"g":0.8,"b":0,"a":1}}""")
        val red = prop("Color", """{"srgb":{"r":1,"g":0,"b":0,"a":1}}""")
        val sup = prop("VerticalAlign", """{"type":"keyword","value":"SUPER"}""")
        val oneEm = prop("VerticalAlign", """{"type":"length","original":{"v":1,"u":"EM"}}""")
        val underline = prop("TextDecorationLine", """["UNDERLINE"]""")
        val solid = prop("BorderRightStyle", "\"SOLID\"")
        for ((first, second, reason) in listOf(
            // Chrome paints only the letter, not the outer padding.
            Triple(listOf(prop("PaddingLeft", """{"px":20}""")), listOf(yellow), "member-chain-painted-spacing"),
            // Chrome paints the inner margin with the outer background.
            Triple(listOf(yellow), listOf(prop("MarginRight", """{"px":20}""")), "member-chain-painted-spacing"),
            // The shift is a share of the 72px parent, not of the paragraph.
            Triple(listOf(prop("FontSize", """{"px":72}""")), listOf(sup), "member-chain-shift-size"),
            // 1em is the wrapper's own size (36px), not the letter's 18px.
            Triple(listOf(oneEm), listOf(prop("FontSize", """{"px":18}""")), "member-chain-shift-size"),
            // The line keeps the wrapper's colour.
            Triple(listOf(underline), listOf(red), "member-chain-line-levels"),
            // The border takes the wrapper's text colour.
            Triple(listOf(solid), listOf(red), "member-chain-border-colour"),
        )) {
            assertEquals(reason, InlineRunFold.Outcome.Bailed(reason), fold(chain(first, second)))
        }
        // The same declarations on ONE level are one box.
        assertTrue(fold(chain(emptyList(), listOf(prop("PaddingLeft", """{"px":20}"""), yellow))) is InlineRunFold.Outcome.Folded)
        assertTrue(fold(chain(listOf(red), listOf(sup))) is InlineRunFold.Outcome.Folded)
    }

    @Test
    fun `a wrapper with text or two boxes is not a chain`() {
        val outer = host(WRAPPED_SUPER_006).children!![0]
        assertTrue(MemberChain.unwrap(outer) is MemberChain.Result.Merged)
        assertEquals(MemberChain.Result.Same, MemberChain.unwrap(outer.copy(_text = "x")))
        assertEquals(MemberChain.Result.Same, MemberChain.unwrap(outer.copy(children = outer.children!! + outer.children!!)))
        assertEquals(MemberChain.Result.Same, MemberChain.unwrap(outer.copy(_tag = "i")))
    }

    private companion object {
        const val WRAPPED_SUPER_006 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-006__1-175","name":"wpt__css-text__boundary-shaping__boundary-shaping-006__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-006__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-006__0-176","name":"boundary-shaping__boundary-shaping-006__0","properties":[],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-006__1-175"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-006__0__0-177","name":"boundary-shaping__boundary-shaping-006__0__0","properties":[],"slot":{"parent":"boundary-shaping__boundary-shaping-006__0-176"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-006__0__0__0-178","name":"boundary-shaping__boundary-shaping-006__0__0__0","properties":[{"type":"VerticalAlign","data":{"type":"keyword","value":"SUPER"}}],"slot":{"parent":"boundary-shaping__boundary-shaping-006__0__0-177"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-006__0__0__0__0-179","name":"boundary-shaping__boundary-shaping-006__0__0__0__0","properties":[],"slot":{"parent":"boundary-shaping__boundary-shaping-006__0__0__0-178"},"text":"f","meta":{"sourceTag":"span"}}]}"""
        const val WRAPPED_SPACE_007 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__boundary-shaping__boundary-shaping-007__1-181","name":"wpt__css-text__boundary-shaping__boundary-shaping-007__1","properties":[{"type":"FontSize","data":{"px":36,"original":{"type":"length","px":36}}},{"type":"FontFamily","data":["test"]},{"type":"LineHeight","data":{"multiplier":1.2,"original":"normal"}}],"text":"ofice","meta":{"runs":[{"text":"of"},{"child":"boundary-shaping__boundary-shaping-007__0"},{"text":"ice"}]}},{"id":"boundary-shaping__boundary-shaping-007__0-182","name":"boundary-shaping__boundary-shaping-007__0","properties":[],"slot":{"parent":"wpt__css-text__boundary-shaping__boundary-shaping-007__1-181"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-007__0__0-183","name":"boundary-shaping__boundary-shaping-007__0__0","properties":[{"type":"PaddingLeft","data":{"px":10}}],"slot":{"parent":"boundary-shaping__boundary-shaping-007__0-182"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-007__0__0__0-184","name":"boundary-shaping__boundary-shaping-007__0__0__0","properties":[],"slot":{"parent":"boundary-shaping__boundary-shaping-007__0__0-183"},"meta":{"sourceTag":"span"}},{"id":"boundary-shaping__boundary-shaping-007__0__0__0__0-185","name":"boundary-shaping__boundary-shaping-007__0__0__0__0","properties":[{"type":"MarginRight","data":{"px":10}}],"slot":{"parent":"boundary-shaping__boundary-shaping-007__0__0__0-184"},"text":"f","meta":{"sourceTag":"span"}}]}"""
    }
}
