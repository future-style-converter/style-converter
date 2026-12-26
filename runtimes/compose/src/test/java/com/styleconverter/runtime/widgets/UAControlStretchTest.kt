package com.styleconverter.runtime.widgets

// Wave 57 (lane L12, U3-stretched-controls) — every measured control kind fills
// the box between its insets. Documents: css-position/
// position-absolute-semi-replaced-stretch-input and -other of the opening run:
// the property lists below are theirs verbatim (every container and every
// control of the two pages carries the same list, only the width differs).
// The expected strings are the Chromium reference in numbers, and the iOS twin
// UAControlStretchTests.swift pins the same ones.
//
// SEEN FAILING without the fix: with `UAControlStretch.handles` reduced to
// BUTTON, `every control fills its box` fails on the first row; with the
// `defaultLabel` or `field` lines removed from UAWidgetsResolve, the label test
// and the password row fail.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.core.variables.ContainingBlock
import com.styleconverter.runtime.layout.InlineBlockAtom
import com.styleconverter.runtime.layout.position.AbsposInsetStretch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UAControlStretchTest {

    /** 7px per character, as in the other pin tables. */
    private val measure: (String) -> Float = { it.length * 7f }

    /** One `.cb` container of the pages with its control inside. */
    private fun page(tag: String, attrs: String?, width: Int, text: String?, option: String? = null): IRComponent {
        val meta = """{"sourceTag":"$tag"${attrs?.let { ",\"attrs\":$it" } ?: ""}}"""
        val label = text?.let { ""","text":"$it"""" } ?: ""
        val kid = option?.let {
            """,{"id":"o","name":"o","properties":[],"slot":{"parent":"c"},"text":"$it","meta":{"sourceTag":"option"}}"""
        } ?: ""
        val json = """{"irVersion":2,"minReaderVersion":2,"components":[""" +
            """{"id":"cb","name":"cb","properties":${CB.replace("150", "$width")}},""" +
            """{"id":"c","name":"c","properties":$ABS,"slot":{"parent":"cb"},"meta":$meta$label}$kid]}"""
        return SlotComposer.compose(IRDocumentDecoder.decode(json)).single()
    }

    /** The op strings the mount hook paints: resolve, stretch, box, plan. */
    private fun pins(cb: IRComponent, width: Int): List<String> {
        val c = cb.children!!.single()
        val spec = requireNotNull(UAWidgetsResolve.resolve(c))
        val used = AbsposInsetStretch.inject(c.properties, ContainingBlock(width.toFloat(), 100f), c._tag)
        val (w, h) = requireNotNull(UAButtonStretch.usedBox(spec, used)) { "no used box for ${c._tag}" }
        return UAControlStretch.plan(spec, w, h, measure).map { it.pin }
    }

    @Test
    fun `every control fills its box`() {
        assertEquals(listOf(
            "fillRRect 0 0 144 94 2 #FFEFEFEF",
            "strokeRRect 0.5 0.5 143 93 2 #FF767676",
            "fillRect 5 6 134 82 #FF767676",
            "fillRect 6 7 132 80 #FF000000",
        ), pins(page("input", """{"type":"color"}""", 150, null), 150))
        assertEquals(listOf(
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "label 'text' 4 52 13.33 ua #FF000000",
        ), pins(page("input", """{"type":"text","value":"text"}""", 350, null), 350))
        assertEquals(listOf(
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "fillCircle 6.33 47.25 1.75 #FF000000",
            "fillCircle 11 47.25 1.75 #FF000000",
            "fillCircle 15.67 47.25 1.75 #FF000000",
            "fillCircle 20.33 47.25 1.75 #FF000000",
        ), pins(page("input", """{"type":"password","value":"pass"}""", 350, null), 350))
        assertEquals(listOf(
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "label 'dd' 4 51 13.33 mono #FF000000",
            "label '/' 21 51 13.33 mono #FF000000",
            "label 'mm' 30 51 13.33 mono #FF000000",
            "label '/' 47 51 13.33 mono #FF000000",
            "label 'yyyy' 56 51 13.33 mono #FF000000",
            "fillRect 329 42 9 2 #FF000000",
            "fillRect 329 41 9 1 #FF808080",
            "fillRect 330 40 1 1 #FF808080",
            "fillRect 336 40 1 1 #FF808080",
            "fillRect 328 42 2 9 #FF808080",
            "fillRect 337 42 2 9 #FF808080",
            "fillRect 329 50 9 2 #FF808080",
        ), pins(page("input", """{"type":"date","value":"text"}""", 350, null), 350))
        assertEquals(listOf(
            "fillRRect 0 0 93 21 2 #FFEFEFEF",
            "strokeRRect 0.5 0.5 92 20 2 #FF767676",
            "label 'Choose File' 8 15 13.33 ua #FF000000",
            "label 'No file chosen' 97 15 13.33 ua #FF000000",
        ), pins(page("input", """{"type":"file"}""", 350, null), 350))
        assertEquals(listOf(
            "fillRRect 1 43 342 8 4 #FFEFEFEF",
            "fillRRect 1 43 171 8 4 #FF0075FF",
            "strokeRRect 1.5 43.5 341 7 4 #80767676",
            "fillCircle 172 47 8 #FF0075FF",
        ), pins(page("input", """{"type":"range"}""", 350, null), 350))
        assertEquals(listOf(
            "fillRRect 0 0 344 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 343 93 2 #FF767676",
            "label 'textarea' 3 15 13.33 mono #FF000000",
            "fillRect 334 90 1 1 #FF666666",
            "fillRect 335 89 1 1 #FF666666",
            "fillRect 336 88 1 1 #FF666666",
            "fillRect 337 87 1 1 #FF666666",
            "fillRect 338 86 1 1 #FF666666",
            "fillRect 339 85 1 1 #FF666666",
            "fillRect 340 84 1 1 #FF666666",
            "fillRect 338 90 1 1 #FF666666",
            "fillRect 339 89 1 1 #FF666666",
            "fillRect 340 88 1 1 #FF666666",
        ), pins(page("textarea", null, 350, "textarea"), 350))
        assertEquals(listOf(
            "fillRRect 0 23.5 344 47 23.5 #FFEFEFEF",
            "fillRRect 0 23.5 47 47 23.5 #FF0075FF",
            "fillRect 23.5 23.5 113.5 47 #FF0075FF",
            "strokeRRect 0.5 24 343 46 23.5 #80767676",
        ), pins(page("progress", """{"value":0.4}""", 350, null), 350))
        assertEquals(listOf(
            "fillRRect 0 24 344 47 20 #FFEFEFEF",
            "fillRRect 1 25 38 45 19 #FF107C10",
            "fillRect 20 25 118 45 #FF107C10",
            "strokeRRect 0.5 24.5 343 46 20 #FFCBCBCB",
        ), pins(page("meter", """{"value":0.4}""", 350, null), 350))
        assertEquals(listOf(
            "fillRRect 0 0 144 94 2 #FFFFFFFF",
            "strokeRRect 0.5 0.5 143 93 2 #FF767676",
            "label 'select' 5 52 13.33 ua #FF000000",
            "polyline 133 45 137 49 141 45 2 #FF000000",
        ), pins(page("select", null, 150, null, option = "select"), 150))
    }

    @Test
    fun `a submit and a reset button without a value show their default label`() {
        fun label(attrs: String, tag: String = "input") =
            UAWidgetsResolve.resolve(page(tag, attrs, 150, null).children!!.single())!!.label
        assertEquals("Submit", label("""{"type":"submit"}"""))
        assertEquals("Reset", label("""{"type":"reset"}"""))
        assertEquals("", label("""{"type":"button"}"""))                    // no default
        assertEquals("", label("""{"type":"submit","value":""}"""))         // empty is a value
        assertEquals("", label("""{"type":"submit"}""", "button"))          // only <input> has one
        assertEquals("", label("""{"type":"reset"}""", "button"))
    }

    @Test
    fun `at its natural size a password shows dots and a plain field its text`() {
        fun ops(spec: UAWidgetsGeometry.Spec) = UAWidgetsGeometry.plan(spec, measure).drop(2).map { it.pin }
        val field = UAWidgetsGeometry.Spec(UAWidgetsGeometry.Kind.TEXTFIELD, label = "ab")
        assertEquals(listOf("label 'ab' 4 15 13.33 ua #FF000000"), ops(field))
        assertEquals(
            listOf("fillCircle 6.33 10.25 1.75 #FF000000", "fillCircle 11 10.25 1.75 #FF000000"),
            ops(field.copy(field = UAWidgetsGeometry.Field.PASSWORD)))
    }

    @Test
    fun `a valid date shows its parts in reading order`() {
        val spec = UAWidgetsGeometry.Spec(UAWidgetsGeometry.Kind.TEXTFIELD, label = "2024-03-09",
            field = UAWidgetsGeometry.Field.DATE)
        val text = UAControlStretch.plan(spec, 344f, 94f, measure).filterIsInstance<UAWidgetOp.Label>()
        assertEquals("09/03/2024", text.joinToString("") { it.text })
    }

    @Test
    fun `short and full bars keep a round end`() {
        fun value(f: Float) = UAControlStretch.plan(
            UAWidgetsGeometry.Spec(UAWidgetsGeometry.Kind.PROGRESS, fraction = f), 100f, 40f, measure)
            .drop(1).dropLast(1).map { it.pin }
        assertEquals(emptyList<String>(), value(0f))
        assertEquals(listOf("fillRRect 0 10 5 20 2.5 #FF0075FF"), value(0.05f))
        assertEquals(listOf("fillRRect 0 10 100 20 10 #FF0075FF"), value(1f))
    }

    /** The nine containers of -stretch-input form seven rows, tops aligned: the
     *  reference has the borders at 21, 137, 253 … and the second one at 191.5
     *  (16px page margin included), and the page is 844px high. */
    @Test
    fun `the containers sit side by side with their tops aligned`() {
        val widths = listOf(150, 150, 150, 150, 350, 350, 350, 350, 350)
        val boxes = widths.map { w ->
            InlineBlockAtom.rootBox(page("input", null, w, null).properties, false, false, false)
        }
        assertEquals(1, InlineBlockAtom.rootSegments(boxes, widths.map { 0.0 })?.count { it.isRun })
        val b = boxes.map { requireNotNull(it) }
        val plan = InlineBlockAtom.rootRowPlan(
            b.map { it.widthPx }, b.map { it.heightPx }, 358.0, InlineBlockAtom.ROOT_ATOM_GAP_PX,
            b.map { it.marginTopPx }, b.map { it.marginRightPx }, b.map { it.marginBottomPx },
            b.map { it.marginLeftPx }, alignTop = b.all { it.alignTop })
        assertEquals(listOf(21.0, 21.0, 137.0, 137.0, 253.0, 369.0, 485.0, 601.0, 717.0), plan.yPx.map { it + 16 })
        assertEquals(191.5, plan.xPx[1] + 16, 0.1)
        assertEquals(844.0, plan.heightPx + 32, 0.0)
        // A row never mixes the two alignments …
        val plain = b[1].copy(alignTop = false)
        assertNull(InlineBlockAtom.rootSegments(listOf(b[0], plain), listOf(0.0, 0.0)))
        // … but an odd box ends the row, it does not undo it.
        fun runs(of: List<InlineBlockAtom.RootBox>) =
            InlineBlockAtom.rootSegments(of, of.map { 0.0 })?.map { it.indices to it.isRun }
        assertEquals(listOf(listOf(0, 1) to true, listOf(2) to false), runs(listOf(plain, plain, b[0])))
        assertEquals(listOf(listOf(0) to false, listOf(1, 2) to true), runs(listOf(plain, b[0], b[1])))
        assertEquals(listOf(listOf(0, 1) to true, listOf(2, 3) to true), runs(listOf(plain, plain, b[0], b[1])))
    }

    private companion object {
        /** wave57-open per-test IR, verbatim: `.cb` and `.abs`. */
        const val CB = """[{"type":"Position","data":"RELATIVE"},{"type":"BorderTopWidth","data":{"px":3}},{"type":"BorderRightWidth","data":{"px":3}},{"type":"BorderBottomWidth","data":{"px":3}},{"type":"BorderLeftWidth","data":{"px":3}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"Height","data":{"type":"length","px":100}},{"type":"Width","data":{"type":"length","px":150}},{"type":"Display","data":"INLINE_BLOCK"},{"type":"VerticalAlign","data":{"type":"keyword","value":"TOP"}},{"type":"MarginTop","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginLeft","data":{"px":5}}]"""
        const val ABS = """[{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"BoxSizing","data":"BORDER_BOX"},{"type":"Top","data":{"px":3}},{"type":"Right","data":{"px":3}},{"type":"Bottom","data":{"px":3}},{"type":"Left","data":{"px":3}},{"type":"OutlineWidth","data":{"type":"length","px":2}},{"type":"OutlineStyle","data":"SOLID"},{"type":"OutlineColor","data":{"srgb":{"r":0,"g":1,"b":0},"original":"lime"}},{"type":"Width","data":"auto"},{"type":"Height","data":"auto"}]"""
    }
}
