// Wave 59 (lane L3) — the box an inline member paints (MemberBox) and the
// browser's own declarations for phrase tags (PhraseMember). The documents are
// converter output: css-overflow/line-clamp/block-ellipsis-004 and -005, and a
// page of ordinary sentences with <code> and <mark>. Twin: MemberBoxTests.swift.
package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.graphics.Color
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import com.styleconverter.runtime.typography.wrapping.FaceMarks
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberBoxTest {

    private fun host(doc: String): IRComponent = SlotComposer.compose(IRDocumentDecoder.decode(doc)).first()

    private fun fold(h: IRComponent): InlineRunFold.Outcome.Folded = InlineRunFold.fold(
        entries = InlineRunPlan.resolve(h.runs, h.children)!!.entries,
        children = h.children!!, hostProperties = h.properties, hostEffectiveLang = h.lang,
    ) as InlineRunFold.Outcome.Folded

    /** The letters a box stands around. */
    private fun InlineRunFold.Outcome.Folded.inside(box: MemberBox) = text.substring(box.start, box.end)

    @Test
    fun `a bordered word has a box with four sides`() {
        val f = fold(host(BLOCK_ELLIPSIS_005))
        val box = f.boxes.single()
        assertEquals("Line 3", f.inside(box))
        // 24px bold Inter: 23 + 6 rows, and 2px of border above and below.
        assertEquals(33f, box.heightPx(23f, 6f))
        assertEquals(2f to 2f, box.leadPx to box.trailPx)
        // The side borders are no longer painted by the strips.
        assertTrue(f.atoms.all { (it.spec.left.paint as InlineAtomRing.Paint.Concrete).a == 0f })
    }

    @Test
    fun `a member with a break inside is one box in two pieces`() {
        val f = fold(host(BLOCK_ELLIPSIS_004))
        val box = f.boxes.single()
        assertEquals("Line 3\nLine 4", f.inside(box))
        val pieces = box.pieces(listOf(
            MemberBox.Fragment(2f, 80.4f, 60f, isFirst = true, isLast = false),
            MemberBox.Fragment(0f, 81f, 90f, isFirst = false, isLast = true)), ascent = 23f)
        // The left border stands before the first piece only, the right one behind the last.
        assertEquals(listOf(MemberBox.Piece(0f, 35f, 80f, 0f), MemberBox.Piece(0f, 65f, 83f, 80f)), pieces)
    }

    @Test
    fun `the pre-break measures spaces and signs of code in its own face`() {
        // Seen on fixtures/properties/typography/inline-code-and-mark (iOS): two spaces in the
        // paragraph's narrower face made a line fit that was too wide.
        val f = fold(host(CODE.replace("npm test", "x.run(1) -v")))
        val marks = FaceMarks.of(f.text, f.text, f.spans)!!
        assertEquals("npm installx.run(1) -v", marks.pieces(marks.text).filter { it.face?.mono == true }.joinToString("") { it.text })
        // The fold still sees every place where a line may break.
        assertEquals(f.text.count { it == ' ' }, marks.text.count { it == ' ' })
        assertTrue('-' in marks.text)
    }

    @Test
    fun `code with a border folds into its sentence`() {
        val f = fold(host(CODE))
        assertEquals("Run npm install first, then npm test in the folder of the project.",
            f.text.filter { it != InlineAtomRing.MARKER && it != MemberSideSpace.JOINER })
        assertEquals(listOf("npm install", "npm test"), f.boxes.map { f.inside(it) })
        val box = f.boxes[0]
        assertEquals(listOf(6f, 6f, 2f, 2f), listOf(box.leadPx, box.trailPx, box.padTopPx, box.padBottomPx))
        assertTrue(box.radius.hasRadius)
        // The range itself paints no second background.
        assertTrue(f.spans.all { it.style.background == null && it.style.mono })
        // 13px in a 16px line, as Chrome computes it; none of a 24px line's size is taken away.
        assertEquals(13f / 16f, f.spans[0].style.fontSizeEm)
        val big = host(CODE).let { it.copy(properties = it.properties + size24) }
        assertNull(fold(big).spans[0].style.fontSizeEm)
    }

    @Test
    fun `mark brings its yellow and strong its weight`() {
        val f = fold(host(MARK))
        assertEquals(Color.Yellow, f.boxes[0].background)
        val h = host(MARK)
        val strong = h.copy(children = h.children!!.map { it.copy(_tag = "strong") })
        assertEquals(700, fold(strong).spans[0].style.fontWeight)
        assertNull(fold(strong).boxes[0].background)
        // `<del>` has a line of its own.
        assertFalse(fold(h.copy(children = h.children!!.map { it.copy(_tag = "del") })).lines.isEmpty())
    }

    @Test
    fun `a background alone needs no box`() {
        val h = host(CODE)
        val bare = h.copy(children = h.children!!.map { k -> k.copy(properties = k.properties.filter { it.type == "BackgroundColor" }) })
        assertTrue(fold(bare).boxes.isEmpty())
        assertTrue(fold(bare).spans.all { it.style.background != null })
    }

    private val size24 = IRProperty("FontSize", Json.parseToJsonElement("""{"px":24,"original":{"type":"length","px":24}}"""))

    private companion object {
        private const val BLOCK_ELLIPSIS_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061","name":"wpt__css-overflow__line-clamp__block-ellipsis-004__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}}],"text":"Line 1 Line 2","meta":{"runs":[{"text":"Line 1"},{"child":"line-clamp__block-ellipsis-004__0__0"},{"text":" Line 2"},{"child":"line-clamp__block-ellipsis-004__0__1"},{"text":" "},{"child":"line-clamp__block-ellipsis-004__0__2"}]}},{"id":"line-clamp__block-ellipsis-004__0__0-062","name":"line-clamp__block-ellipsis-004__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-004__0__1-063","name":"line-clamp__block-ellipsis-004__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-004__0__2-064","name":"line-clamp__block-ellipsis-004__0__2","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"text":"Line 3 Line 4","meta":{"sourceTag":"span","runs":[{"text":"Line 3"},{"child":"line-clamp__block-ellipsis-004__0__2__0"},{"text":" Line 4"}]}},{"id":"line-clamp__block-ellipsis-004__0__2__0-065","name":"line-clamp__block-ellipsis-004__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"line-clamp__block-ellipsis-004__0__2-064"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""
        private const val BLOCK_ELLIPSIS_005 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066","name":"wpt__css-overflow__line-clamp__block-ellipsis-005__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}}],"text":"Line 1 Line 2 Line 4","meta":{"runs":[{"text":"Line 1"},{"child":"line-clamp__block-ellipsis-005__0__0"},{"text":" Line 2"},{"child":"line-clamp__block-ellipsis-005__0__1"},{"text":" "},{"child":"line-clamp__block-ellipsis-005__0__2"},{"child":"line-clamp__block-ellipsis-005__0__3"},{"text":" Line 4"}]}},{"id":"line-clamp__block-ellipsis-005__0__0-067","name":"line-clamp__block-ellipsis-005__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-005__0__1-068","name":"line-clamp__block-ellipsis-005__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-005__0__2-069","name":"line-clamp__block-ellipsis-005__0__2","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"text":"Line 3","meta":{"sourceTag":"span"}},{"id":"line-clamp__block-ellipsis-005__0__3-070","name":"line-clamp__block-ellipsis-005__0__3","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-005__0-066"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""
        private const val CODE = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"inline-box-tags__0-018","name":"inline-box-tags__0","properties":[],"text":"Run first, then in the folder of the project.","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"Run "},{"child":"inline-box-tags__0__0"},{"text":" first, then "},{"child":"inline-box-tags__0__1"},{"text":" in the folder of the project."}]}},{"id":"inline-box-tags__0__0-019","name":"inline-box-tags__0__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"PaddingTop","data":{"px":2.0}},{"type":"PaddingRight","data":{"px":5.0}},{"type":"PaddingBottom","data":{"px":2.0}},{"type":"PaddingLeft","data":{"px":5.0}},{"type":"BorderTopLeftRadius","data":{"px":4.0}},{"type":"BorderTopRightRadius","data":{"px":4.0}},{"type":"BorderBottomRightRadius","data":{"px":4.0}},{"type":"BorderBottomLeftRadius","data":{"px":4.0}}],"slot":{"parent":"inline-box-tags__0-018"},"text":"npm install","meta":{"sourceTag":"code","role":"ws-after"}},{"id":"inline-box-tags__0__1-020","name":"inline-box-tags__0__1","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0.9333333333333333,"g":0.9333333333333333,"b":0.9333333333333333},"original":"#eee"}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderRightColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0.7333333333333333,"g":0.7333333333333333,"b":0.7333333333333333},"original":"#bbb"}},{"type":"PaddingTop","data":{"px":2.0}},{"type":"PaddingRight","data":{"px":5.0}},{"type":"PaddingBottom","data":{"px":2.0}},{"type":"PaddingLeft","data":{"px":5.0}},{"type":"BorderTopLeftRadius","data":{"px":4.0}},{"type":"BorderTopRightRadius","data":{"px":4.0}},{"type":"BorderBottomRightRadius","data":{"px":4.0}},{"type":"BorderBottomLeftRadius","data":{"px":4.0}}],"slot":{"parent":"inline-box-tags__0-018"},"text":"npm test","meta":{"sourceTag":"code"}}]}"""
        private const val MARK = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"inline-box-tags__1-021","name":"inline-box-tags__1","properties":[],"text":"The of this sentence, and a of text.","meta":{"sourceTag":"p","role":"ws-after","runs":[{"text":"The "},{"child":"inline-box-tags__1__0"},{"text":" of this sentence, and a "},{"child":"inline-box-tags__1__1"},{"text":" of text."}]}},{"id":"inline-box-tags__1__0-022","name":"inline-box-tags__1__0","properties":[{"type":"PaddingTop","data":{"px":0.0}},{"type":"PaddingRight","data":{"px":4.0}},{"type":"PaddingBottom","data":{"px":0.0}},{"type":"PaddingLeft","data":{"px":4.0}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}}],"slot":{"parent":"inline-box-tags__1-021"},"text":"important words","meta":{"sourceTag":"mark","role":"ws-after"}},{"id":"inline-box-tags__1__1-023","name":"inline-box-tags__1__1","properties":[{"type":"PaddingTop","data":{"px":0.0}},{"type":"PaddingRight","data":{"px":4.0}},{"type":"PaddingBottom","data":{"px":0.0}},{"type":"PaddingLeft","data":{"px":4.0}},{"type":"BorderTopWidth","data":{"px":1.0}},{"type":"BorderRightWidth","data":{"px":1.0}},{"type":"BorderBottomWidth","data":{"px":1.0}},{"type":"BorderLeftWidth","data":{"px":1.0}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1.0,"g":0.6470588235294118,"b":0.0},"original":"orange"}}],"slot":{"parent":"inline-box-tags__1-021"},"text":"second mark that is long enough to need two lines","meta":{"sourceTag":"mark"}}]}"""
    }
}
