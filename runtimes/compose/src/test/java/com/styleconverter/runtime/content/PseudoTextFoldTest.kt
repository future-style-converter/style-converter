package com.styleconverter.runtime.content

// Wave-50 lane B3 — pin table for PseudoTextFold, the component rewrite that
// folds an ordinary element's baked `::after` glyphs onto the END of its own
// text (CSS 2.1 §12.1 order: element content, then ::after).
//
// WHY THESE ROWS. Every `pseudos` payload below is VERBATIM from
// tools/titan/runs/wave49-final/sections/*/per-test-ir — the same bytes the
// Android capture consumed when it painted NOTHING for
// css-counter-styles/cjk-decimal/counter-cjk-decimal (android f 0.9407,
// semantic presence 0.000 against the ref's 0.946) and lost the "A5"/"A2"
// runs of css-lists/counter-reset-reversed-pseudo-001 (android f 0.9884 vs
// iOS P 0.9999). The surrounding IRComponent is built through the runtime's
// own constructor because the wire→component hop is IRDocumentDecoder's job
// (it flattens `meta.role` → `role`, `text` → `_text`), not this fold's.
//
// The last two rows pin the DOUBLE-RENDER guard: a folded bucket must
// disappear from ContentApplier's wrapper, or the same glyphs paint twice.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PseudoTextFoldTest {

    /** Parse one wire `pseudos` object exactly as the decoder retains it. */
    private fun pseudos(json: String): JsonObject =
        Json.parseToJsonElement(json) as JsonObject

    // ── The corpus payloads, verbatim ───────────────────────────────────

    /** counter-cjk-decimal component __15: an ::after-ONLY CJK counter row. */
    private val cjkAfterOnly = pseudos(
        """{"after": {"properties": {"content": "\"一二三四五\""}, "_text": "一二三四五", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}}"""
    )

    /** counter-reset-reversed-pseudo-001 component __0__0: before + after. */
    private val beforeAndAfter = pseudos(
        """{"before": {"properties": {"counter-increment": "foo -1", "content": "\"B\" \"7\""}, "_text": "B7", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}, "after": {"properties": {"counter-increment": "foo -2", "content": "\"A\" \"5\""}, "_text": "A5", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}}"""
    )

    /** counter-list-item component __1__0__0: the ::after trails item text. */
    private val listItemAfter = pseudos(
        """{"before": {"properties": {"content": "\"1\" \" \""}, "_text": "1 ", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}, "after": {"properties": {"content": "\" \" \"1\""}, "_text": " 1", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}}"""
    )

    /** contain-content-011 component __3: the one STYLED ::after in corpus. */
    private val styledAfter = pseudos(
        """{"after": {"properties": {"content": "\"25\"", "font-size": "3em"}, "_lossy": true, "_lossyReasons": ["em/rem", "generated-content-baked"], "_text": "25"}}"""
    )

    /** scope-pseudo-element component __1__0: a real inline-block BOX. */
    private val boxAfter = pseudos(
        """{"after": {"properties": {"content": "\"A\"", "width": "20px", "height": "20px", "display": "inline-block", "background-color": "tomato"}, "_text": "A", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}}"""
    )

    /**
     * A SYNTHETIC host carrying both bucket shapes at once: a box-shaped
     * `::before` (the declaration set of WPT css-pseudo/before-as-flex-
     * container, the corpus's only block-level generated box) and a
     * text-shaped `::after`. Synthetic deliberately — the census in
     * PseudoTextFold's KDoc found ZERO corpus documents with this pair, and
     * the guard exists so the ordering inversion cannot appear the moment
     * one does. (Wave-50 skeptic S3.)
     */
    private val boxBeforeTextAfter = pseudos(
        """{"before": {"properties": {"content": "\"A B\"", "display": "flex", "justify-content": "space-between", "width": "200px", "height": "100px", "background": "green"}, "_text": "A B"}, "after": {"properties": {"content": "\"25\""}, "_text": "25", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}}"""
    )

    /** attr-notype-fallback component __4: `content: ""`, no baked `_text`. */
    private val emptyContentAfter = pseudos(
        """{"after": {"properties": {"content": "\"\""}, "_lossy": true, "_lossyReasons": ["baked-attr"]}}"""
    )

    /** A bare host with the given bucket — the corpus shape: no properties. */
    private fun host(
        bucket: JsonObject?,
        text: String? = null,
        role: String? = "ws-after",
        children: List<IRComponent>? = null,
        runs: List<IRRun>? = null,
        properties: List<IRProperty> = emptyList(),
    ) = IRComponent(
        id = "host-1", name = "host", properties = properties,
        children = children, _text = text, runs = runs,
        pseudos = bucket, role = role,
    )

    // ── The fold ────────────────────────────────────────────────────────

    @Test
    fun `an after-only CJK bucket becomes the component's own text`() {
        // The counter-cjk-decimal shape: nothing but generated content, which
        // is exactly why the Android capture was blank.
        val folded = PseudoTextFold.resolve(host(cjkAfterOnly))
        assertTrue(folded.afterFolded)
        assertEquals("一二三四五", folded.component._text)
        // No styling declarations in this bucket → the host's typed list is
        // untouched, so nothing about its box changes.
        assertTrue(folded.component.properties.isEmpty())
    }

    @Test
    fun `the after run appends to the host's own text in CSS 2_1 section 12_1 order`() {
        // counter-list-item: marker "1." + ::before "1 " + text "a" +
        // ::after " 1" — iOS paints "1. 1 a 1", Android painted "1. 1 a".
        // The ::before stays with the wrapper: this item is no box (BeforeAsOwnText).
        val folded = PseudoTextFold.resolve(host(listItemAfter, text = "a"))
        assertTrue(folded.afterFolded)
        assertEquals("a 1", folded.component._text)
    }

    @Test
    fun `the before bucket is left for the wrapper, untouched`() {
        val folded = PseudoTextFold.resolve(host(beforeAndAfter))
        // Only the ::after is claimed — this lane deliberately does not move
        // the ::before run (55 corpus tests carry a before-only bucket).
        assertEquals("A5", folded.component._text)
        // The wire object is kept WHOLE — consuming is not erasing: the
        // `before` side still has to reach the wrapper, and ContentsUnboxing's
        // `pseudos != null` veto plus the wire's re-derivability both read it.
        val kept = folded.component.pseudos
        assertNotNull(kept)
        assertNotNull(kept!!["before"])
        assertNotNull(kept["after"])
    }

    @Test
    fun `a styled after folds its typed declarations onto the host`() {
        // contain-content-011: `font-size: 3em` on the sole ink of a host
        // that declares no size of its own, so the em base is the 16px
        // document default (css-values-4 section 6.1.1) — the render site
        // resolves the symbolic wire shape.
        val folded = PseudoTextFold.resolve(host(styledAfter))
        assertTrue(folded.afterFolded)
        assertEquals("25", folded.component._text)
        val fontSize = folded.component.properties.single { it.type == "FontSize" }
        assertTrue(fontSize.data.toString().contains("\"EM\""))
    }

    // ── The refusals, each named rather than silent ──────────────────────

    @Test
    fun `a bucket that declares a real box is left to PseudoBoxFold's claim path`() {
        // width/height/background-color on an inline-block ::after is a BOX,
        // not a text run: folding its "A" would drop the 20x20 tomato square.
        val folded = PseudoTextFold.resolve(host(boxAfter))
        assertFalse(folded.afterFolded)
        assertNull(folded.component._text)
    }

    @Test
    fun `meta_runs owns the content slot, so nothing is folded`() {
        // schema/spec/03-children.md section 4.1: a resolved run plan makes
        // the renderer drop the text slot — a fold into it would vanish.
        val folded = PseudoTextFold.resolve(
            host(cjkAfterOnly, runs = listOf(IRRun(text = "x")))
        )
        assertFalse(folded.afterFolded)
        assertNull(folded.component._text)
    }

    @Test
    fun `an after on a parent with children is refused, not mis-ordered`() {
        // css-pseudo-4 section 4.1 places ::after AFTER the children; the
        // host's own text paints BEFORE them, so the fold would reverse it.
        val kid = IRComponent(id = "k", name = "k")
        val folded = PseudoTextFold.resolve(host(cjkAfterOnly, children = listOf(kid)))
        assertFalse(folded.afterFolded)
    }

    @Test
    fun `a body-root bucket stays with RootPseudoBox`() {
        val root = host(cjkAfterOnly, role = "body-root")
        val folded = PseudoTextFold.resolve(root)
        assertFalse(folded.afterFolded)
        // Identity, not a copy: RootPseudoBox owns the root-scope bucket and
        // would double-render anything this fold also claimed.
        assertSame(root, folded.component)
        assertNull(folded.component._text)
    }

    @Test
    fun `content empty-string bakes no glyphs, so there is nothing to fold`() {
        // css-content-3 section 2: `content: ""` generates a box with no ink.
        val folded = PseudoTextFold.resolve(host(emptyContentAfter))
        assertFalse(folded.afterFolded)
    }

    @Test
    fun `styling refuses when the pseudo is not the component's sole ink`() {
        // One uniform run cannot carry two sizes: the host's "x" would be
        // repainted at 3em along with the pseudo's "25".
        val folded = PseudoTextFold.resolve(host(styledAfter, text = "x"))
        assertFalse(folded.afterFolded)
        assertEquals("x", folded.component._text)
    }

    @Test
    fun `a relative pseudo font-size under a host that declares its own size is refused`() {
        // css-values-4 section 6.1.1: the pseudo's em resolves against the
        // ORIGINATING element's size, but a FontSize appended to the host's
        // own list resolves against what the HOST inherited. Different base
        // → refuse rather than paint the wrong size. (Zero corpus carriers.)
        val sized = IRProperty("FontSize", Json.parseToJsonElement("""{"px":32}"""))
        val folded = PseudoTextFold.resolve(host(styledAfter, properties = listOf(sized)))
        assertFalse(folded.afterFolded)
    }

    @Test
    fun `an after under a box-shaped before is refused, not painted first`() {
        // ComponentRenderer runs PseudoTextFold FIRST and PseudoBoxFold
        // SECOND, and PseudoBoxFold splices the claimed ::before box in as
        // the host's FIRST child — which does not exist yet when the
        // children guard above runs. Folding the ::after into `_text` would
        // therefore paint it BEFORE that box, inverting css-pseudo-4 §4.1's
        // ::before / content / ::after order. Refuse instead.
        val bare = host(boxBeforeTextAfter)
        val folded = PseudoTextFold.resolve(bare)
        assertFalse(folded.afterFolded)
        // Untouched instance: the wrapper path still owns both buckets.
        assertSame(bare, folded.component)
        assertNull(folded.component._text)
        // Control: the SAME ::after bucket folds when the ::before is a
        // plain text bucket — so this test fails on the guard, not on the
        // bridge refusing the payload.
        val textBefore = pseudos(
            """{"before": {"properties": {"content": "\"B\""}, "_text": "B"}, "after": {"properties": {"content": "\"25\""}, "_text": "25"}}"""
        )
        val control = PseudoTextFold.resolve(host(textBefore))
        assertTrue(control.afterFolded)
        assertEquals("25", control.component._text)
    }

    @Test
    fun `a component without pseudos comes back as the same instance`() {
        val bare = host(null)
        val folded = PseudoTextFold.resolve(bare)
        assertSame(bare, folded.component)
        assertFalse(folded.afterFolded)
    }

    // ── Wave 53 (lane L1, nested-list-extractor D): ::before into runs ──

    /**
     * N5 — css-lists/counter-reset-reversed-nested.html's `Two`: the
     * wave52-ship per-test IR `pseudos` VERBATIM (tools/titan/runs/wave52-ship/
     * sections/css-lists/per-test-ir/wpt__css-lists__counter-reset-reversed-
     * nested.json, sha256 e1dd5c58…) with the two strings the fixed extractor +
     * counter bake produce substituted (`"11"` → `"2"`, `_text` "11. " → "2. ";
     * tools/titan/extract-fixture-implied-close.test.mjs N1 pins them).
     */
    private val nestedTwoBefore = pseudos(
        """{"before": {"properties": {"counter-increment": "foo -1", "content": "\"2\" \". \""}, "_text": "2. ", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}}"""
    )

    @Test
    fun `N5 a run-plan li folds its before into the leading run and drops the wrapper`() {
        // CSS 2.1 §12.1 / §9.2.1.1: the ::before is the first inline content,
        // in the anonymous block with "Two", AHEAD of the nested block <ol>.
        val two = IRComponent(
            id = "counter-reset-reversed-nested__0__1-383", name = "counter-reset-reversed-nested__0__1",
            properties = listOf(IRProperty("Display", Json.parseToJsonElement("\"BLOCK\""))),
            _text = "Two", _tag = "li", pseudos = nestedTwoBefore,
            runs = listOf(IRRun(text = "Two "), IRRun(child = "counter-reset-reversed-nested__0__1__0")),
        )
        val folded = PseudoTextFold.resolve(two)
        // The ::after channel is untouched (there is none here).
        assertFalse(folded.afterFolded)
        // Both paint channels lead with the marker; the child entry stays second.
        assertEquals("2. Two ", folded.component.runs!![0].text)
        assertEquals("counter-reset-reversed-nested__0__1__0", folded.component.runs!![1].child)
        assertEquals("2. Two", folded.component._text)
        // `before` left the copy's pseudos (the map itself stays non-null)…
        assertNotNull(folded.component.pseudos)
        assertNull(folded.component.pseudos!!["before"])
        // …so the Row { before, content } wrapper is never built for it.
        // MUTATION (executed, tools/titan/results/wave53-lists-bakes/_note.md):
        // keeping `before` in the copy turns this red (double paint).
        val cfg = PseudoBucketExtractor.extractBeforeAfterConfig(
            folded.component.pseudos, folded.component.role, afterFolded = folded.afterFolded
        )
        assertNull(cfg?.before)
    }

    @Test
    fun `N5 control the runs carrier whose before has no baked text is the same instance`() {
        // display-contents-dynamic-before-after-001 __1__3, wave52-ship
        // per-test IR verbatim: the corpus's only other runs+pseudos component.
        val c = IRComponent(
            id = "display-contents-dynamic-before-after-001__1__3-052",
            name = "display-contents-dynamic-before-after-001__1__3", _text = "S",
            pseudos = pseudos("""{"before": {"properties": {"color": "green", "display": "contents", "border": "1px solid red"}}}"""),
            runs = listOf(IRRun(text = "S"), IRRun(child = "display-contents-dynamic-before-after-001__1__3__0")),
        )
        val folded = PseudoTextFold.resolve(c)
        assertSame(c, folded.component)
        assertFalse(folded.afterFolded)
    }

    @Test
    fun `a child-first run list keeps its before for the wrapper`() {
        // No leading text run to prefix: the pre-wave-53 behaviour, named.
        val c = host(listItemAfter, text = "a", runs = listOf(IRRun(child = "k"), IRRun(text = "a")))
        val folded = PseudoTextFold.resolve(c)
        assertSame(c, folded.component)
        assertFalse(folded.afterFolded)
    }

    // ── Wave 57 (L9 U4): a heading made of its ::before alone ───────────

    /** counter-reset-increment-overflow-underflow __0__0, wave57-open wire. */
    private val headingBefore = pseudos(
        """{"before": {"properties": {"counter-increment": "over-counter 50000000", "content": "\"2050000000\""}, "_text": "2050000000", "_lossy": true, "_lossyReasons": ["generated-content-baked"]}}"""
    )

    @Test
    fun `a heading with nothing but a before takes it as its own text`() {
        val h3 = IRComponent(id = "h", name = "h", _tag = "h3", pseudos = headingBefore, role = "ws-after")
        val folded = PseudoTextFold.resolve(h3)
        // The heading's own text now, so its bold 1.17em face applies.
        assertEquals("2050000000", folded.component._text)
        // ... and the wrapper has nothing left to paint a second time.
        assertNull(PseudoBucketExtractor.extractBeforeAfterConfig(
            folded.component.pseudos, folded.component.role, afterFolded = folded.afterFolded)?.before)
    }

    @Test
    fun `a paragraph with its own line height takes its before as its own text`() {
        // css-counter-styles/counter-style-at-rule/descriptor-suffix's first
        // `<p>`: `line-height: 150%`, content "-2" from its counter.
        val lineHeight = IRProperty("LineHeight",
            Json.parseToJsonElement("""{"multiplier":1.5,"original":{"type":"percentage","value":150}}"""))
        val p = IRComponent(id = "p", name = "p", _tag = "p", pseudos = headingBefore,
            properties = listOf(lineHeight))
        assertEquals("2050000000", PseudoTextFold.resolve(p).component._text)
        // Without one there is nothing the wrapper's text would miss.
        val plain = p.copy(properties = emptyList())
        assertSame(plain, PseudoTextFold.resolve(plain).component)
    }

    @Test
    fun `other tags and headings with content keep their before in the wrapper`() {
        val base = IRComponent(id = "h", name = "h", _tag = "h3", pseudos = headingBefore)
        val kid = IRComponent(id = "k", name = "k")
        // A div has no UA face to lose; text or a child means the ::before is
        // not the whole content. Each comes back as the same instance.
        for (c in listOf(base.copy(_tag = "div"), base.copy(_tag = null),
                         base.copy(_text = "x"), base.copy(children = listOf(kid)))) {
            assertSame(c, PseudoTextFold.resolve(c).component)
        }
    }

    // ── The double-render guard ─────────────────────────────────────────

    @Test
    fun `a folded after disappears from the wrapper config`() {
        val cfg = PseudoBucketExtractor.extractBeforeAfterConfig(
            beforeAndAfter, role = "ws-after", afterFolded = true
        )
        // The ::before still rides the wrapper; the ::after does not, or the
        // glyphs would paint twice — once in the host's text, once beside it.
        assertNotNull(cfg)
        assertNotNull(cfg!!.before)
        assertNull(cfg.after)
    }

    @Test
    fun `an unfolded after still rides the wrapper`() {
        // The default keeps every pre-wave-50 caller byte-identical.
        val cfg = PseudoBucketExtractor.extractBeforeAfterConfig(
            beforeAndAfter, role = "ws-after"
        )
        assertNotNull(cfg!!.after)
        assertEquals(
            listOf<ContentValue>(ContentValue.Text("A5")),
            cfg.after!!.content
        )
    }
}
