package com.styleconverter.runtime.typography.inline

// Wave 44 (lane U1) — the inline-run FOLD pins, on the REAL WIRE.
//
// The four Folded documents below are tools/titan/runs/wave43-final/
// sections/<section>/per-test-ir/<test>.json VERBATIM (minified only — no
// key or value was altered), i.e. the exact bytes the wave-43 Android
// gate consumed for the measured victims:
//   hyphens-manual-inline-010  android-ref 0.6570  (3 members → 3 LINES)
//   hyphens-manual-inline-011  android-ref 0.8480
//   hyphens-auto-inline-010    android-ref 0.9303
//   CSS2 inherit-computed-001  android-ref 0.8378
// The two Bailed documents are the same-run payloads of hyphens-out-of-
// flow-001 (abspos member — deferred by scope) and text-decoration-
// inset-014 (a <u> member whose UA underline never rides the wire),
// trimmed to their runs host (+ its child) with the host's dangling
// slot removed; every kept byte is verbatim.
//
// Each wire test decodes + composes through the PRODUCTION path
// (IRDocumentDecoder → SlotComposer → InlineRunPlan.resolve), exactly
// like the harness screens, so a fold that works on hand-built entries
// but dies on the wire cannot pass. Synthetic cases then pin each bail
// rule in isolation.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRDocumentDecoder
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.renderer.SlotComposer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineRunFoldTest {

    /** Decode + compose a captured v2 document, return root [index]. */
    private fun root(doc: String, index: Int): IRComponent =
        SlotComposer.compose(IRDocumentDecoder.decode(doc))[index]

    /** Resolve the host's runs plan (production resolver), then fold. */
    private fun foldOf(host: IRComponent): InlineRunFold.Outcome {
        // The production plan the renderer seam hands the fold.
        val plan = InlineRunPlan.resolve(host.runs, host.children)
        assertNotNull("the wire must resolve a runs plan", plan)
        return InlineRunFold.fold(
            entries = plan!!.entries,
            children = host.children!!,
            hostProperties = host.properties,
            // The seam passes LocalContentLanguage.current — the host's
            // own decoded meta.lang is exactly that value here.
            hostEffectiveLang = host.lang,
        )
    }

    // ── the four measured victims, verbatim wire ─────────────────────────

    @Test
    fun `hyphens-manual-inline-010 - three members fold to one paragraph, span hyphens adopted`() {
        // Roots: [0] instruction <p>, [1] the runs host, [2] reference div.
        val outcome = foldOf(root(MANUAL_INLINE_010, 1))
        val folded = outcome as InlineRunFold.Outcome.Folded
        // "DNA " + span text + "." — ONE flowing paragraph, the exact
        // string of the reference div the ref renders identically.
        assertEquals("DNA means Deoxyribonucleic acid.", folded.text)
        // The host declares no Hyphens; the span's MANUAL governs the
        // paragraph and is appended LAST so the own-list-first read wins.
        assertTrue(folded.adoptedHyphens)
        assertEquals("Hyphens", folded.properties.last().type)
        assertEquals(JsonPrimitive("MANUAL"), folded.properties.last().data)
        // Exactly one Hyphens in the merged list (never a duplicate).
        assertEquals(1, folded.properties.count { it.type == "Hyphens" })
        assertEquals(0, folded.droppedEmptyMembers)
    }

    @Test
    fun `hyphens-manual-inline-011 - soft hyphens survive the fold verbatim`() {
        // Roots: [0] the runs host (this capture has no instruction <p>).
        val outcome = foldOf(root(MANUAL_INLINE_011, 0))
        val folded = outcome as InlineRunFold.Outcome.Folded
        // The span's two U+00AD stay in place — rule A / the manual-mode
        // hyphen materialization are downstream pipeline stages, not ours.
        assertEquals("DNA means Deoxy­ribo­nucleic acid.", folded.text)
        assertTrue(folded.adoptedHyphens)
        assertEquals(JsonPrimitive("MANUAL"), folded.properties.last().data)
    }

    @Test
    fun `hyphens-auto-inline-010 - AUTO adoption with a matching language`() {
        val outcome = foldOf(root(AUTO_INLINE_010, 0))
        val folded = outcome as InlineRunFold.Outcome.Folded
        // "There are " + "new engines now" + "." — one paragraph.
        assertEquals("There are new engines now.", folded.text)
        // Span `hyphens: auto` + lang "en" == host lang "en" → adopted;
        // the paragraph can select the English dictionary downstream.
        assertTrue(folded.adoptedHyphens)
        assertEquals(JsonPrimitive("AUTO"), folded.properties.last().data)
    }

    @Test
    fun `inherit-computed-001 - the painted empty em becomes ONE atom marker in the string`() {
        // Wave 45 (lane X2) — the ATOM RING on the verbatim wire: the em's
        // `border: inherit` (wire dialect: four Border*Color "inherit"
        // longhands, style/width dropped by BorderExpander) resolves
        // against the host's `border: medium solid` to a painted ring, so
        // the fold now emits string + one placeholder instead of a drop.
        val outcome = foldOf(root(INHERIT_COMPUTED_001, 0))
        val folded = outcome as InlineRunFold.Outcome.Folded
        // "… size " + <em/> + " and …": the space BEFORE the em survives,
        // the one after it collapses THROUGH the atom marker (css-text-3
        // §4.1.1 crosses element boundaries) — exactly the Chromium ref's
        // "size ▮and" paint order.
        assertEquals(
            "This line is all in one font size \uFFFCand there is no red.",
            folded.text)
        // One atom, bound to the em (host child index 1), no drops left.
        assertEquals(1, folded.atoms.size)
        assertEquals(0, folded.droppedEmptyMembers)
        assertEquals(1, folded.atoms[0].memberIndex)
        // The k-th marker ↔ atoms[k] contract: exactly one marker, at the
        // position the collapse math left it.
        assertEquals(1, folded.text.count { it == InlineAtomRing.MARKER })
        // The decoded ring: every side inherits the host's computed border
        // — solid, `medium` (3px, no declared width), currentColor (the
        // host's BorderColor "medium" mis-expansion is unparseable and the
        // host declares no `color`, so the sentinel defers to the ink).
        val spec = folded.atoms[0].spec
        listOf(spec.top, spec.right, spec.bottom, spec.left).forEach { side ->
            assertEquals(3f, side.widthPx)
            assertEquals("SOLID", side.style)
            assertEquals(InlineAtomRing.Paint.CurrentColor, side.paint)
        }
        // GEOMETRY PINNED — the ref's measured ring at the host's resolved
        // 19.2px (`font-size: larger` = 16 × 1.2): border-box 6px wide
        // (3+0+3), 29.23px tall (Inter (1984+494)/2048 × 19.2 + 3 + 3) —
        // the wave44-final ref rasterises it 6×29 at x=289..294, y=36..64.
        val (ringW, ringH) = InlineAtomRing.ringSizePx(spec, 19.2f)
        assertEquals(6f, ringW, 0.001f)
        assertEquals(29.231f, ringH, 0.01f)
        // No member declared Hyphens → nothing adopted, nothing appended:
        // the paragraph property list is the host's own, unchanged.
        assertEquals(false, folded.adoptedHyphens)
        assertEquals(root(INHERIT_COMPUTED_001, 0).properties.size, folded.properties.size)
    }

    // ── the two deferred shapes, verbatim wire ───────────────────────────

    // ── Wave 53 (lane L2, F2) — the PAINT-INERT OUT-OF-FLOW member ───────
    //
    // Until wave 53 the pin below asserted Bailed("member-prop:Position"):
    // the abspos span sent the host to the stacked fallback, one paragraph
    // per text run, which split `high­way` into `h` / `igh­way` (android
    // P 0.9685, DEGENERATE). OUT_OF_FLOW_001_HOST3 is byte-identical to
    // wave52-ship's wire (checked component by component); the four new
    // payloads are wave52-ship per-test IR VERBATIM (minified; a nested
    // host's own slot dropped, as the existing trimmed payloads do).
    // MUTATION PROOF: tools/titan/results/wave53-soft-hyphen/_note.md §3
    // (M-F2-off / M-F2-wide, red → restore byte-exact sha256 → green).

    @Test
    fun `hyphens-out-of-flow-001 - the paint-inert abspos member drops and the word folds whole`() {
        val outcome = foldOf(root(OUT_OF_FLOW_001_HOST3, 0))
        // `h` + (abspos, dropped) + `igh­way` → ONE word, its soft hyphen
        // intact for the leaf pipeline (F1 then breaks it `high‐`/`way`).
        val folded = outcome as InlineRunFold.Outcome.Folded
        assertEquals("high\u00ADway", folded.text)
        // The drop is counted — the seam's breadcrumb names it (seam-2).
        assertEquals(1, folded.droppedOutOfFlowMembers)
        // Nothing else rode: no adoption (the member declares no Hyphens),
        // no empty-member drop, no atom, no span.
        assertEquals(false, folded.adoptedHyphens)
        assertEquals(0, folded.droppedEmptyMembers)
        assertTrue(folded.atoms.isEmpty() && folded.spans.isEmpty())
        // The host's own MANUAL governs the paragraph, untouched.
        assertEquals(JsonPrimitive("MANUAL"), folded.properties.last { it.type == "Hyphens" }.data)
    }

    @Test
    fun `hyphens-out-of-flow-002 box 4 - the split highway folds to one dictionary word`() {
        // `high` + (abspos) + `way`, `hyphens: auto`, lang en: the merged
        // word reaches Minikin's dictionary exactly like box 1's leaf.
        val folded = foldOf(root(OUT_OF_FLOW_002_HOST4, 0)) as InlineRunFold.Outcome.Folded
        assertEquals("highway", folded.text)
        assertEquals(1, folded.droppedOutOfFlowMembers)
        assertEquals(JsonPrimitive("AUTO"), folded.properties.last { it.type == "Hyphens" }.data)
    }

    @Test
    fun `hypothetical-inline-alone-on-second-line - a VISIBLE abspos member still bails`() {
        // `Line 2` paints (no transparent Color, PaddingLeft) — not inert,
        // so the wave-44 bail stands verbatim. The pin that turns red when
        // the predicate is widened to "any abspos".
        val outcome = foldOf(root(HYPOTHETICAL_LINE2_HOST, 0))
        assertEquals("member-prop:Position", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `ch-unit-001 - an empty abspos member never reaches the out-of-flow arm`() {
        // A text-less member takes the EMPTY arm first, where Position /
        // BackgroundColor were never admitted — the F2 arm sits on the
        // glyph side only. (On device this RELATIVE host never folds at
        // all — ComponentRenderer's lane-P exclusion — the fold-level bail
        // is pinned so a future reorder cannot start dropping it.)
        val outcome = foldOf(root(CH_UNIT_001_HOST, 0))
        assertEquals("member-prop:BackgroundColor", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `static-inside-inline-001 - a tagless abspos member keeps the tag wall`() {
        // The converter omits sourceTag for `<div>`s (InlineRunFold's tag
        // wall banner); the tag check precedes the F2 arm.
        val outcome = foldOf(root(STATIC_INSIDE_INLINE_001_HOST, 0))
        assertEquals("member-tag:none", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `the inert predicate needs BOTH out-of-flow and transparent ink`() {
        // Synthetic negatives on the verbatim member shape: an in-flow
        // transparent span (no Position) and an opaque abspos span — each
        // refused, so the fold never drops a box that could paint or flow.
        val member = root(OUT_OF_FLOW_001_HOST3, 0).children!![0]
        assertTrue(InertOutOfFlowMember.admits(member))
        assertEquals(false, InertOutOfFlowMember.admits(
            member.copy(properties = member.properties.filter { it.type != "Position" })))
        assertEquals(false, InertOutOfFlowMember.admits(
            member.copy(properties = member.properties.filter { it.type != "Color" })))
        assertEquals(false, InertOutOfFlowMember.admits(member.copy(properties = member.properties.map {
            if (it.type == "Position") IRProperty("Position", JsonPrimitive("RELATIVE")) else it })))
        assertEquals(false, InertOutOfFlowMember.admits(member.copy(properties = member.properties +
            IRProperty("BackgroundColor", Json.parseToJsonElement("""{"srgb":{"r":0,"g":1,"b":0}}""")))))
    }

    // ── Wave 53 fix pass (L2 skeptic D2 / D3 / D4 / D7) ──────────────────
    // The pin above only REMOVES declarations, so three predicate halves
    // were unproven (skeptic mutations x1-x5 survived 42/42). Each test
    // below is a synthetic negative on the VERBATIM wave52-ship member
    // (OUT_OF_FLOW_001_HOST3's abspos span) changing ONE fact; the
    // positive control proves the edit, not the shape, is what refuses.
    // MUTATION PROOF: tools/titan/results/wave53-soft-hyphen/_note.md
    // "## Fix pass" (x1-x8, red → restore byte-exact sha256 → green).

    /** The verbatim member with its Color declaration replaced by [json]. */
    private fun memberWithColor(json: String): IRComponent {
        // The abspos `<span>` of out-of-flow-001 box 3, decoded on the wire.
        val member = root(OUT_OF_FLOW_001_HOST3, 0).children!![0]
        // Swap only the Color data; Position ABSOLUTE stays as authored.
        return member.copy(properties = member.properties.map {
            if (it.type == "Color") IRProperty("Color", Json.parseToJsonElement(json)) else it
        })
    }

    @Test
    fun `the inert predicate refuses every colour that is not fully transparent`() {
        // Positive control: the verbatim transparent ink still passes.
        assertTrue(InertOutOfFlowMember.admits(
            memberWithColor("""{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}""")))
        // `color: red` — the converter omits alpha for an opaque colour
        // (schema/spec/02-values.md; css-color-4 §4.1: absent = 1), so an
        // abspos red span paints glyphs: dropping it would erase ink.
        // Red under "any declared Color is transparent" (x5) and "a
        // missing alpha is transparent" (x3).
        assertEquals(false, InertOutOfFlowMember.admits(
            memberWithColor("""{"srgb":{"r":1,"g":0,"b":0},"original":"red"}""")))
        // Half-transparent ink still paints (css-color-4 §4.2 alpha
        // compositing) — red under "any explicit alpha is transparent" (x2).
        assertEquals(false, InertOutOfFlowMember.admits(
            memberWithColor("""{"srgb":{"r":0,"g":0,"b":0,"a":0.5}}""")))
        // D7: a malformed, non-primitive alpha REFUSES — it must never
        // throw out of the fold (red under the throwing cast, x7).
        assertEquals(false, InertOutOfFlowMember.admits(
            memberWithColor("""{"srgb":{"r":0,"g":0,"b":0,"a":{"v":0}}}""")))
    }

    @Test
    fun `the inert predicate refuses structure and border colours, and admits fixed`() {
        // The verbatim abspos + transparent member (admitted as authored).
        val member = root(OUT_OF_FLOW_001_HOST3, 0).children!![0]
        // CSS 2.1 §9.3.1: `position: fixed` is out of flow exactly like
        // absolute — admitted (red if FIXED is dropped from the set, x6).
        assertTrue(InertOutOfFlowMember.admits(member.copy(properties = member.properties.map {
            if (it.type == "Position") IRProperty("Position", JsonPrimitive("FIXED")) else it })))
        // A member with its own nested node or text runs is not ONE inert
        // box — its subtree could paint (red if the structure check is
        // deleted, x1).
        assertEquals(false, InertOutOfFlowMember.admits(
            member.copy(children = listOf(member.copy(id = "nested", name = "nested")))))
        assertEquals(false, InertOutOfFlowMember.admits(member.copy(runs = listOf(IRRun(text = "abspos")))))
        // D4: the converter's `border: inherit` dialect — four
        // Border*Color {"original":"inherit"} and nothing else, which
        // InlineAtomRing decodes as the HOST's painted border — must not be
        // dropped as inert; an authored bare colour refuses with it (no
        // carrier needs the tolerance). Red if it is re-admitted (x8).
        assertEquals(false, InertOutOfFlowMember.admits(member.copy(properties = member.properties +
            IRProperty("BorderTopColor", Json.parseToJsonElement("""{"original":"inherit"}""")))))
        assertEquals(false, InertOutOfFlowMember.admits(member.copy(properties = member.properties +
            IRProperty("BorderLeftColor", Json.parseToJsonElement("""{"srgb":{"r":1,"g":0,"b":0},"original":"red"}""")))))
    }

    @Test
    fun `hyphens-out-of-flow-001 as a mark member - a UA-painted tag is not dropped`() {
        // D3: the F2 arm is gated on InlineRunFold's no-UA-styling TEXT
        // ring. `<mark>`'s UA yellow background (HTML rendering §15.3.4)
        // never rides the wire, so a transparent abspos <mark> still
        // paints a box: the fold refuses it instead of dropping it
        // (red if the arm's TEXT_MEMBER_TAGS test is removed, x4). Since
        // wave 59 a `<mark>` in flow folds, so the position is the reason.
        val doc = OUT_OF_FLOW_001_HOST3.replace(
            "\"meta\":{\"sourceTag\":\"span\"}", "\"meta\":{\"sourceTag\":\"mark\"}")
        // The member's tag is the ONLY byte that changed.
        assertTrue(doc != OUT_OF_FLOW_001_HOST3)
        val outcome = foldOf(root(doc, 0))
        assertEquals("member-prop:Position", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `text-decoration-inset-014 - the trimmed wire (no inherited Color) folds with a black line`() {
        // The line's colour no longer has to equal the text's (wave 57, lane
        // L3): the paragraph paints it from the member's own declaration.
        val outcome = foldOf(root(INSET_014_HOST, 0)) as InlineRunFold.Outcome.Folded
        assertEquals(
            listOf(com.styleconverter.runtime.typography.DecorationColorOps.Rgba(0f, 0f, 0f, 1f)),
            outcome.lines.map { it.color },
        )
    }

    @Test
    fun `text-decoration-inset-014 - with the runtime's merged host Color the u member folds with an underline span`() {
        // The same wire, with the inherited Color the seam's merged list
        // carries (body `color: black` → div → h1) appended — the exact
        // shape the fold sees at runtime.
        val host = root(INSET_014_HOST, 0)
        val plan = InlineRunPlan.resolve(host.runs, host.children)
        val outcome = InlineRunFold.fold(
            entries = plan!!.entries,
            children = host.children!!,
            hostProperties = host.properties + IRProperty(
                "Color",
                kotlinx.serialization.json.Json.parseToJsonElement(
                    """{"srgb":{"r":0,"g":0,"b":0},"original":"black"}"""
                )
            ),
            hostEffectiveLang = host.lang,
        )
        val folded = outcome as InlineRunFold.Outcome.Folded
        // "the " + u text + " fox" — one flowing paragraph.
        assertEquals("the ultra-quick brown fox", folded.text)
        // Exactly one span: the <u>'s UA underline over its glyphs
        // (HTML rendering §15.3.3), decoration color proven equal to the
        // effective ink so the span-colored line is exact.
        assertEquals(1, folded.spans.size)
        val span = folded.spans[0]
        assertEquals("ultra-quick brown", folded.text.substring(span.start, span.end))
        assertTrue(span.style.underline)
        // No other attribution rides: ink/size/weight all inherit.
        assertEquals(null, span.style.ink)
        assertEquals(null, span.style.fontSizePx)
        assertEquals(null, span.style.fontWeight)
        // BoxDecorationBreak is inert for a box this ring does not paint
        // and the u has no border — no stated loss to report.
        assertTrue(span.statedLossTypes.isEmpty())
    }

    // ── synthetic pins for each remaining gate rule ──────────────────────

    /** Hand-built text-leaf member with [props] and optional [lang]. */
    private fun member(
        tag: String,
        text: String?,
        props: List<IRProperty> = emptyList(),
        lang: String? = null,
    ) = IRComponent(
        id = "m", name = "m", properties = props,
        _text = text, _tag = tag, lang = lang,
    )

    /** One text run + one child member, the minimal foldable shape. */
    private fun entries(runText: String) = listOf(
        InlineRunPlan.Entry.Text(runText),
        InlineRunPlan.Entry.Child(0),
    )

    @Test
    fun `cross-boundary space collapse - run trailing space eats the member's leading space`() {
        val outcome = InlineRunFold.fold(
            entries = entries("a "),
            children = listOf(member("span", " b")),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        // "a " + " b" → "a b": one collapsible space survives (§4.1.1).
        assertEquals("a b", (outcome as InlineRunFold.Outcome.Folded).text)
    }

    @Test
    fun `hyphens conflict - a member contradicting the host's declaration bails`() {
        val outcome = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(member("span", "y", listOf(IRProperty("Hyphens", JsonPrimitive("MANUAL"))))),
            // Host declared NONE: adopting the member's MANUAL would strip
            // soft hyphens the member wants kept (or vice versa).
            hostProperties = listOf(IRProperty("Hyphens", JsonPrimitive("NONE"))),
            hostEffectiveLang = null,
        )
        assertEquals("hyphens-conflict", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `hyphens conflict - two members disagreeing bail`() {
        val outcome = InlineRunFold.fold(
            entries = listOf(InlineRunPlan.Entry.Child(0), InlineRunPlan.Entry.Child(1)),
            children = listOf(
                member("span", "a", listOf(IRProperty("Hyphens", JsonPrimitive("MANUAL")))),
                member("span", "b", listOf(IRProperty("Hyphens", JsonPrimitive("AUTO"))), lang = null),
            ),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        // MANUAL then AUTO: no single paragraph mode is faithful to both.
        assertEquals("hyphens-conflict", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `auto adoption - a member language diverging from the paragraph's bails`() {
        val outcome = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(
                member("span", "y", listOf(IRProperty("Hyphens", JsonPrimitive("AUTO"))), lang = "fr"),
            ),
            // Paragraph language is English — a French dictionary cannot
            // be selected for the whole paragraph (§6.1 language-appropriate).
            hostProperties = emptyList(),
            hostEffectiveLang = "en",
        )
        assertEquals("hyphens-lang-divergence", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `host gates - text-transform and vertical writing modes bail`() {
        // text-transform would rewrite the merged string downstream and move the members'
        // boundaries. Since wave 60 the fold writes upper and lower case piece by piece
        // (MemberCase); `capitalize` needs its neighbours' letters and is still refused.
        fun tt(keyword: String) = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(member("span", "y")),
            hostProperties = listOf(IRProperty("TextTransform", JsonPrimitive(keyword))),
            hostEffectiveLang = null,
        )
        assertEquals("X Y", (tt("UPPERCASE") as InlineRunFold.Outcome.Folded).text)
        assertEquals("host-text-transform", (tt("CAPITALIZE") as InlineRunFold.Outcome.Bailed).reason)
        // A vertical host renders through the rotated branch — uncalibrated.
        val wm = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(member("span", "y")),
            hostProperties = listOf(IRProperty("WritingMode", JsonPrimitive("VERTICAL_RL"))),
            hostEffectiveLang = null,
        )
        assertEquals("host-vertical-writing-mode", (wm as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `member gates - strut-bearing empty member and tab content bail`() {
        // FontSize on an EMPTY inline still contributes its strut to the
        // line box (CSS 2.1 §10.8) — dropping it would shrink the line.
        val strut = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(member("em", null, listOf(IRProperty("FontSize", JsonPrimitive(32))))),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("member-prop:FontSize", (strut as InlineRunFold.Outcome.Bailed).reason)
        // A tab would be rewritten by tab-size expansion downstream.
        val tab = InlineRunFold.fold(
            entries = entries("x\ty "),
            children = listOf(member("span", "z")),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("contains-tab", (tab as InlineRunFold.Outcome.Bailed).reason)
    }

    // ── wave 45 (lane X2) — the ATOM RING gate, in isolation ─────────────

    /** A JSON border-color payload with a resolved sRGB (the wire shape). */
    private fun srgb(r: Double, g: Double, b: Double) = kotlinx.serialization.json.buildJsonObject {
        put("srgb", kotlinx.serialization.json.buildJsonObject {
            put("r", JsonPrimitive(r)); put("g", JsonPrimitive(g)); put("b", JsonPrimitive(b))
        })
    }

    @Test
    fun `atom ring - a paint-inert empty member still drops (no style anywhere)`() {
        // Color + a REAL border-color but no border-style on member or
        // host: css-backgrounds-3 §3.2 paints nothing → the wave-44 drop
        // path is preserved byte-identically (dropped and REPORTED).
        val outcome = InlineRunFold.fold(
            entries = entries("a "),
            children = listOf(member("em", null, listOf(
                IRProperty("Color", srgb(1.0, 0.0, 0.0)),
                IRProperty("BorderTopColor", srgb(0.0, 0.0, 0.0)),
            ))),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        val folded = outcome as InlineRunFold.Outcome.Folded
        assertEquals("a", folded.text.trimEnd())
        assertEquals(1, folded.droppedEmptyMembers)
        assertEquals(0, folded.atoms.size)
    }

    @Test
    fun `atom ring - an empty member with its OWN styled border becomes an atom`() {
        // Declared style + width + color on the member itself (no dialect
        // decode involved): a 2px solid red top-only ring.
        val outcome = InlineRunFold.fold(
            entries = entries("a "),
            children = listOf(member("span", null, listOf(
                IRProperty("BorderTopStyle", JsonPrimitive("SOLID")),
                IRProperty("BorderTopWidth", kotlinx.serialization.json.buildJsonObject { put("px", JsonPrimitive(2)) }),
                IRProperty("BorderTopColor", srgb(1.0, 0.0, 0.0)),
            ))),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        val folded = outcome as InlineRunFold.Outcome.Folded
        // The marker occupies the member's slot; nothing was dropped.
        assertEquals("a \uFFFC", folded.text)
        assertEquals(1, folded.atoms.size)
        assertEquals(0, folded.droppedEmptyMembers)
        val spec = folded.atoms[0].spec
        // The styled side: declared width + concrete declared color.
        assertEquals(2f, spec.top.widthPx)
        assertEquals(InlineAtomRing.Paint.Concrete(1f, 0f, 0f, 1f), spec.top.paint)
        // Unstyled sides compute to width 0 (§3.1) — they never paint.
        assertEquals(0f, spec.right.widthPx)
        assertEquals(0f, spec.bottom.widthPx)
        assertEquals(0f, spec.left.widthPx)
    }

    @Test
    fun `atom ring - border-inherit over an unpainted host stays a drop`() {
        // The dialect decode routes the side to the host — whose computed
        // border is styleless → the inherited side is styleless too
        // (css-cascade-4 §7.3): paint-inert, so the drop path is kept.
        val outcome = InlineRunFold.fold(
            entries = entries("a "),
            children = listOf(member("em", null, listOf(
                IRProperty("BorderTopColor", kotlinx.serialization.json.buildJsonObject { put("original", JsonPrimitive("inherit")) }),
            ))),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        val folded = outcome as InlineRunFold.Outcome.Folded
        assertEquals(1, folded.droppedEmptyMembers)
        assertEquals(0, folded.atoms.size)
    }

    @Test
    fun `atom ring - a strut-bearing painted empty member still bails`() {
        // FontSize changes the strut AND the ring's content height — the
        // atom admission set excludes it, so the member bails even though
        // its border would paint.
        val outcome = InlineRunFold.fold(
            entries = entries("a "),
            children = listOf(member("em", null, listOf(
                IRProperty("BorderTopStyle", JsonPrimitive("SOLID")),
                IRProperty("FontSize", JsonPrimitive(32)),
            ))),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("member-prop:FontSize", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `atom ring - a source U+FFFC bails the fold (marker alias guard)`() {
        // A literal OBJECT REPLACEMENT CHARACTER in source text would be
        // indistinguishable from an atom marker — the fold declines.
        val outcome = InlineRunFold.fold(
            entries = entries("a \uFFFC "),
            children = listOf(member("span", "b")),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("contains-object-replacement", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `member gates - a member with text-only nested runs flattens (wave 47)`() {
        // Wave 44 bailed EVERY member with its own runs; the wave-47
        // nested ring flattens the {text, <br>} shapes — a runs list of
        // bare text entries is the degenerate (break-less) case and is
        // exactly the member's own text, so the fold is faithful.
        val nested = member("span", "y").copy(
            runs = listOf(com.styleconverter.runtime.core.ir.IRRun(text = "y")),
        )
        val outcome = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(nested),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("x y", (outcome as InlineRunFold.Outcome.Folded).text)
    }

    // ── wave 47 (lane Z6) — the STYLED-SPAN + BR rings ───────────────────

    @Test
    fun `block-ellipsis-004 - brs fold to newlines and the styled span rides as one attributed range`() {
        // Roots: [0] the line-clamp host (brs + the bold-italic-1.5em
        // bordered span whose own runs nest one more br).
        val outcome = foldOf(root(BLOCK_ELLIPSIS_004, 0))
        val folded = outcome as InlineRunFold.Outcome.Folded
        // Four forced-break lines; every collapsible space around a break
        // falls (css-text-3 §4.1.2) — the exact lines Chromium paints.
        // Wave 59: with the strips of the side borders, on the lines of the letters they touch.
        val strip = InlineAtomRing.MARKER
        val wj = MemberSideSpace.JOINER
        assertEquals("Line 1\nLine 2\n$strip${wj}Line 3\nLine 4$wj$strip$wj", folded.text)
        // ONE styled member: the span, covering its flattened subtree.
        assertEquals(1, folded.spans.size)
        val span = folded.spans[0]
        assertEquals("Line 3\nLine 4", folded.text.substring(span.start, span.end))
        // The wire's purple / bold / italic / 1.5em, typed.
        val ink = span.style.ink!!
        assertEquals(0.5019608f, ink.r, 1e-4f)
        assertEquals(0f, ink.g, 1e-4f)
        assertEquals(0.5019608f, ink.b, 1e-4f)
        assertEquals(1f, ink.a, 1e-4f)
        assertEquals(700, span.style.fontWeight)
        assertTrue(span.style.italic)
        assertEquals(1.5f, span.style.fontSizeEm!!, 1e-6f)
        assertEquals(null, span.style.fontSizePx)
        // Wave 59: the 2px solid blue border is painted by the member's box.
        assertTrue(span.statedLossTypes.isEmpty())
        val box = folded.boxes.single()
        assertEquals(span.start to span.end, box.start to box.end)
        assertEquals(2f to 2f, box.leadPx to box.trailPx)
    }

    @Test
    fun `block-ellipsis-002 - a text-and-br-only host stays stacked (br-stacked-equivalent)`() {
        // The stacked fallback already renders one block per anonymous
        // run — exactly the forced-break line structure — and this test
        // PASSES on both natives (android-ref 0.9884 / ios-ref 0.9813 —
        // first measured at wave46-final, re-measured byte-identical at
        // wave49-final by retro P2e, so the label is the run the numbers
        // still hold at): the ring must not move its calibrated pixels.
        val outcome = foldOf(root(BLOCK_ELLIPSIS_002, 0))
        assertEquals("br-stacked-equivalent", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `br ring - spaces around a folded break fall on both sides`() {
        val outcome = InlineRunFold.fold(
            entries = listOf(
                InlineRunPlan.Entry.Text("a "),
                InlineRunPlan.Entry.Child(0),   // <br>
                InlineRunPlan.Entry.Text(" b "),
                InlineRunPlan.Entry.Child(1),   // glyph member (arms the ring)
            ),
            children = listOf(member("br", null), member("span", "c")),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        // "a " loses its line-end space, " b " loses its line-start one
        // (css-text-3 §4.1.2); the member boundary collapse is unchanged.
        assertEquals("a\nb c", (outcome as InlineRunFold.Outcome.Folded).text)
    }

    @Test
    fun `styled ring - a small-caps host takes a coloured member and one of another size`() {
        fun fold(type: String, data: String, caps: String) = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(member("span", "y", listOf(IRProperty(type, kotlinx.serialization.json.Json.parseToJsonElement(data))))),
            hostProperties = listOf(IRProperty("FontVariantCaps", JsonPrimitive(caps))),
            hostEffectiveLang = null,
        )
        assertEquals(1, (fold("Color", """{"srgb":{"r":1,"g":0,"b":0}}""", "SMALL_CAPS") as InlineRunFold.Outcome.Folded).spans.size)
        // Wave 61: the capitals of the line and of the member are written here, 0.7 of the size each has.
        val sized = fold("FontSize", """{"px":10}""", "SMALL_CAPS") as InlineRunFold.Outcome.Folded
        assertEquals("X Y", sized.text)
        assertEquals(listOf(0.7f to null, null to 7f), sized.spans.filter { sized.text[it.start] != ' ' }.map { it.style.fontSizeEm to it.style.fontSizePx })
        assertTrue(sized.properties.none { it.type == "FontVariantCaps" })
        assertTrue(fold("FontSize", """{"px":10}""", "NORMAL") is InlineRunFold.Outcome.Folded)
    }

    /** Wave 61: `font-variant-caps: normal` in a line of small capitals (css-fonts-4 §6.6). */
    @Test
    fun `styled ring - a member without the small capitals of its line`() {
        fun small(vararg host: IRProperty) = InlineRunFold.fold(
            entries = listOf(InlineRunPlan.Entry.Text("Ab "), InlineRunPlan.Entry.Child(0), InlineRunPlan.Entry.Text(" Ef")),
            children = listOf(member("span", "Cd", listOf(IRProperty("FontVariantCaps", JsonPrimitive("NORMAL"))))),
            hostProperties = listOf(IRProperty("FontVariantCaps", JsonPrimitive("SMALL_CAPS"))) + host, hostEffectiveLang = null)
        val line = small() as InlineRunFold.Outcome.Folded
        assertEquals("AB Cd EF", line.text)
        assertEquals(listOf("B", "F"), line.spans.filter { it.style.fontSizeEm == 0.7f }.map { line.text.substring(it.start, it.end) })
        assertTrue(line.properties.none { it.type == "FontVariantCaps" })
        // `uppercase` leaves nothing small in the line; the member has its own letters.
        val upper = small(IRProperty("TextTransform", JsonPrimitive("UPPERCASE"))) as InlineRunFold.Outcome.Folded
        assertTrue(upper.spans.none { it.style.fontSizeEm != null })
        assertTrue(small(IRProperty("FontSynthesisSmallCaps", JsonPrimitive("NONE"))) is InlineRunFold.Outcome.Bailed)
    }

    @Test
    fun `nested ring - a plain nested span folds flat (wave 48 admits one-level glyph members)`() {
        // Wave 47 pinned this exact shape as the `nested-member-tag:span`
        // wall; lane W4 breaches it — a nested member admitted by the span
        // ring folds, its glyphs carrying the composed attribution (plain
        // here, so no span is emitted and the paragraph is uniform).
        val inner = member("span", "z")
        val nested = member("span", "y z").copy(
            children = listOf(inner),
            runs = listOf(
                com.styleconverter.runtime.core.ir.IRRun(text = "y "),
                com.styleconverter.runtime.core.ir.IRRun(child = "m"),
            ),
        )
        val outcome = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(nested),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        val folded = outcome as InlineRunFold.Outcome.Folded
        assertEquals("x y z", folded.text)
        assertTrue(folded.spans.isEmpty())
    }

    @Test
    fun `nested ring - depth two folds (wave 60 round 6, tokens in tokens)`() {
        // Highlighters nest tokens to any depth; each level is flattened.
        val leaf = member("sup", "w")
        val inner = member("span", "z w").copy(
            children = listOf(leaf),
            runs = listOf(
                com.styleconverter.runtime.core.ir.IRRun(text = "z "),
                com.styleconverter.runtime.core.ir.IRRun(child = "m"),
            ),
        )
        val nested = member("span", "y z w").copy(
            children = listOf(inner),
            runs = listOf(
                com.styleconverter.runtime.core.ir.IRRun(text = "y "),
                com.styleconverter.runtime.core.ir.IRRun(child = "m"),
            ),
        )
        val outcome = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(nested),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("x y z w", (outcome as InlineRunFold.Outcome.Folded).text)
    }

    @Test
    fun `nested ring - a nested tag outside the span ring still walls`() {
        // `rt` has UA semantics (ruby annotation) no span expresses —
        // the finer-grained wave-47 reason survives for foreign tags.
        val inner = member("rt", "z")
        val nested = member("span", "y z").copy(
            children = listOf(inner),
            runs = listOf(
                com.styleconverter.runtime.core.ir.IRRun(text = "y "),
                com.styleconverter.runtime.core.ir.IRRun(child = "m"),
            ),
        )
        val outcome = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(nested),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("nested-member-tag:rt", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    @Test
    fun `nested ring - an unclaimed nested child refuses the flatten`() {
        val innerBr = member("br", null)
        val nested = member("span", "y").copy(
            children = listOf(innerBr),
            // The runs list never references the br — flattening would
            // silently vanish it (the outer fold consumes the member).
            runs = listOf(com.styleconverter.runtime.core.ir.IRRun(text = "y")),
        )
        val outcome = InlineRunFold.fold(
            entries = entries("x "),
            children = listOf(nested),
            hostProperties = emptyList(),
            hostEffectiveLang = null,
        )
        assertEquals("nested-unclaimed", (outcome as InlineRunFold.Outcome.Bailed).reason)
    }

    // ── wave 48 (lane W4) — the UA-styled + nested-glyph rings, verbatim ─

    @Test
    fun `subelements-002 host 1 - the i member and its nested sup fold with composed spans`() {
        // wave48-cal android-ref 0.7649 / ios-ref 0.7272: the two hosts
        // paint TEN stacked blocks where Chromium flows two lines. Roots
        // here: [0] the first `div.test` host, [1] the second.
        val outcome = foldOf(root(SUBELEMENTS_002_HOSTS, 0))
        val folded = outcome as InlineRunFold.Outcome.Folded
        // "Einstein said that " + <i>e = mc<sup>2</sup></i> + "." — ONE
        // flowing line, exactly the ref's paint order.
        assertEquals("Einstein said that e = mc2.", folded.text)
        // Two pieces: the i's own glyphs (UA italic, HTML rendering
        // §15.3.4) and the nested sup (italic inherited + UA smaller +
        // the super shift), per-piece since the attribution differs.
        assertEquals(2, folded.spans.size)
        val italicPiece = folded.spans[0]
        assertEquals("e = mc", folded.text.substring(italicPiece.start, italicPiece.end))
        assertTrue(italicPiece.style.italic)
        assertEquals(null, italicPiece.style.fontSizeEm)
        assertEquals(null, italicPiece.style.shift)
        val supPiece = folded.spans[1]
        assertEquals("2", folded.text.substring(supPiece.start, supPiece.end))
        assertTrue(supPiece.style.italic)
        // UA `font-size: smaller` — one ×1.2 ladder step down.
        assertEquals(1f / 1.2f, supPiece.style.fontSizeEm!!, 1e-6f)
        // UA `vertical-align: super`, parent = the paragraph (the i
        // declares no size, so the factor stays 1).
        assertEquals(
            InlineSpanRing.VerticalShift(up = true, parentPx = null, parentEm = 1f),
            supPiece.style.shift
        )
        // The host's own UNDERLINE is a host property (painted by the
        // paragraph pipeline over the whole line) — never a member span.
        assertTrue(folded.spans.none { it.style.underline })
    }

    @Test
    fun `subelements-002 host 2 - three nested sups fold as three super pieces`() {
        val outcome = foldOf(root(SUBELEMENTS_002_HOSTS, 1))
        val folded = outcome as InlineRunFold.Outcome.Folded
        // `Is <i>a<sup>n</sup> + b<sup>n</sup> = c<sup>n</sup></i> ever
        // true for n > 2.` — the exact one-line merge the ref paints.
        assertEquals("Is an + bn = cn ever true for n > 2.", folded.text)
        // Six pieces: i-text / sup / i-text / sup / i-text / sup.
        assertEquals(6, folded.spans.size)
        val supPieces = folded.spans.filter { it.style.shift != null }
        assertEquals(3, supPieces.size)
        supPieces.forEach { span ->
            assertEquals("n", folded.text.substring(span.start, span.end))
            assertTrue(span.style.shift!!.up)
            assertEquals(1f / 1.2f, span.style.fontSizeEm!!, 1e-6f)
        }
        // Every piece inherits the i's UA slant.
        assertTrue(folded.spans.all { it.style.italic })
    }

    @Test
    fun `inset-005 u host - direct sup and sub members fold with their UA shifts`() {
        // wave48-cal android-ref 0.913 / ios-ref 0.915: the u subtree
        // stacked five blocks ("ultra-" / "quick" / " b" / "row" / "n").
        // Here the u is itself the runs HOST (its parent h1 still bails
        // on the u's diverging decoration color in the un-merged wire) —
        // its own TextDecorationColor is a host property, ungated.
        val outcome = foldOf(root(INSET_005_U_HOST, 0))
        val folded = outcome as InlineRunFold.Outcome.Folded
        assertEquals("ultra-quick brown", folded.text)
        assertEquals(2, folded.spans.size)
        val sup = folded.spans[0]
        assertEquals("quick", folded.text.substring(sup.start, sup.end))
        assertEquals(InlineSpanRing.VerticalShift(up = true, parentPx = null, parentEm = 1f), sup.style.shift)
        val sub = folded.spans[1]
        assertEquals("row", folded.text.substring(sub.start, sub.end))
        assertEquals(InlineSpanRing.VerticalShift(up = false, parentPx = null, parentEm = 1f), sub.style.shift)
        // Both carry the UA smaller factor; neither is italic.
        assertTrue(folded.spans.all { it.style.fontSizeEm == 1f / 1.2f && !it.style.italic })
    }

    companion object {
        // tools/titan/runs/wave43-final/sections/css-text/per-test-ir/
        // wpt__css-text__hyphens__hyphens-manual-inline-010.json — verbatim.
        private val MANUAL_INLINE_010 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphens-manual-inline-010__0-255","name":"wpt__css-text__hyphens__hyphens-manual-inline-010__0","properties":[],"text":"Test passes if the characters inside of each black-bordered rectangles are laid out identically. Only \"ucleic\" should be outside of the black-bordered rectangles.","meta":{"sourceTag":"p","lang":"en"}},{"id":"wpt__css-text__hyphens__hyphens-manual-inline-010__1-256","name":"wpt__css-text__hyphens__hyphens-manual-inline-010__1","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":32,"original":{"type":"length","px":32}}},{"type":"MarginBottom","data":{"original":{"v":0.25,"u":"EM"}}},{"type":"Width","data":{"type":"length","original":{"v":10,"u":"CH"}}}],"text":"DNA .","meta":{"role":"ws-after","lang":"en","runs":[{"text":"DNA "},{"child":"hyphens__hyphens-manual-inline-010__1__0"},{"text":"."}]}},{"id":"hyphens__hyphens-manual-inline-010__1__0-257","name":"hyphens__hyphens-manual-inline-010__1__0","properties":[{"type":"Hyphens","data":"MANUAL"}],"slot":{"parent":"wpt__css-text__hyphens__hyphens-manual-inline-010__1-256"},"text":"means Deoxyribonucleic acid","meta":{"sourceTag":"span","lang":"en"}},{"id":"wpt__css-text__hyphens__hyphens-manual-inline-010__2-258","name":"wpt__css-text__hyphens__hyphens-manual-inline-010__2","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":32,"original":{"type":"length","px":32}}},{"type":"MarginBottom","data":{"original":{"v":0.25,"u":"EM"}}},{"type":"Width","data":{"type":"length","original":{"v":10,"u":"CH"}}},{"type":"Hyphens","data":"NONE"}],"text":"DNA means Deoxyribonucleic acid.","meta":{"lang":"en"}}]}"""

        // …/wpt__css-text__hyphens__hyphens-manual-inline-011.json — verbatim.
        private val MANUAL_INLINE_011 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphens-manual-inline-011__0-259","name":"wpt__css-text__hyphens__hyphens-manual-inline-011__0","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":32,"original":{"type":"length","px":32}}},{"type":"Width","data":{"type":"length","original":{"v":10,"u":"CH"}}}],"text":"DNA .","meta":{"runs":[{"text":"DNA "},{"child":"hyphens__hyphens-manual-inline-011__0__0"},{"text":"."}]}},{"id":"hyphens__hyphens-manual-inline-011__0__0-260","name":"hyphens__hyphens-manual-inline-011__0__0","properties":[{"type":"Hyphens","data":"MANUAL"}],"slot":{"parent":"wpt__css-text__hyphens__hyphens-manual-inline-011__0-259"},"text":"means Deoxy­ribo­nucleic acid","meta":{"sourceTag":"span"}}]}"""

        // …/wpt__css-text__hyphens__hyphens-auto-inline-010.json — verbatim.
        private val AUTO_INLINE_010 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphens-auto-inline-010__0-240","name":"wpt__css-text__hyphens__hyphens-auto-inline-010__0","properties":[{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"FontSize","data":{"px":32,"original":{"type":"length","px":32}}},{"type":"Width","data":{"type":"length","original":{"v":6,"u":"CH"}}}],"text":"There are .","meta":{"lang":"en","runs":[{"text":"There are "},{"child":"hyphens__hyphens-auto-inline-010__0__0"},{"text":"."}]}},{"id":"hyphens__hyphens-auto-inline-010__0__0-241","name":"hyphens__hyphens-auto-inline-010__0__0","properties":[{"type":"Hyphens","data":"AUTO"}],"slot":{"parent":"wpt__css-text__hyphens__hyphens-auto-inline-010__0-240"},"text":"new engines now","meta":{"sourceTag":"span","lang":"en"}}]}"""

        // tools/titan/runs/wave43-final/sections/CSS2/per-test-ir/
        // wpt__CSS2__cascade__inherit-computed-001.json — verbatim.
        private val INHERIT_COMPUTED_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__cascade__inherit-computed-001__0-100","name":"wpt__CSS2__cascade__inherit-computed-001__0","properties":[{"type":"FontSize","data":{"original":{"type":"relative","keyword":"larger"}}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"original":"medium"}},{"type":"BorderRightColor","data":{"original":"medium"}},{"type":"BorderBottomColor","data":{"original":"medium"}},{"type":"BorderLeftColor","data":{"original":"medium"}}],"text":"This line is all size and there is no red.","meta":{"sourceTag":"p","runs":[{"text":"This line is all "},{"child":"cascade__inherit-computed-001__0__0"},{"text":" size "},{"child":"cascade__inherit-computed-001__0__1"},{"text":" and there is no red."}]}},{"id":"cascade__inherit-computed-001__0__0-101","name":"cascade__inherit-computed-001__0__0","properties":[],"slot":{"parent":"wpt__css2__cascade__inherit-computed-001__0-100"},"text":"in one font","meta":{"sourceTag":"span","role":"ws-after"}},{"id":"cascade__inherit-computed-001__0__1-102","name":"cascade__inherit-computed-001__0__1","properties":[{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"BorderTopColor","data":{"original":"inherit"}},{"type":"BorderRightColor","data":{"original":"inherit"}},{"type":"BorderBottomColor","data":{"original":"inherit"}},{"type":"BorderLeftColor","data":{"original":"inherit"}}],"slot":{"parent":"wpt__css2__cascade__inherit-computed-001__0-100"},"meta":{"sourceTag":"em"}}]}"""

        // tools/titan/runs/wave43-final/sections/css-text/per-test-ir/
        // wpt__css-text__hyphens__hyphens-out-of-flow-001.json — host __3 and
        // its abspos child, verbatim (siblings trimmed).
        private val OUT_OF_FLOW_001_HOST3 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphens-out-of-flow-001__3-273","name":"wpt__css-text__hyphens__hyphens-out-of-flow-001__3","properties":[{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"MarginTop","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginLeft","data":{"px":5}},{"type":"Width","data":{"type":"length","original":{"v":6,"u":"CH"}}},{"type":"Hyphens","data":"MANUAL"}],"text":"high­way","meta":{"role":"ws-after","runs":[{"text":"h"},{"child":"hyphens__hyphens-out-of-flow-001__3__0"},{"text":"igh­way"}]}},{"id":"hyphens__hyphens-out-of-flow-001__3__0-274","name":"hyphens__hyphens-out-of-flow-001__3__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"wpt__css-text__hyphens__hyphens-out-of-flow-001__3-273"},"text":"abspos","meta":{"sourceTag":"span"}}]}"""
        // wave52-ship per-test IR, VERBATIM (minified): hyphens-out-of-flow-002 host __4 + its abspos child.
        private val OUT_OF_FLOW_002_HOST4 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hyphens__hyphens-out-of-flow-002__4-289","name":"wpt__css-text__hyphens__hyphens-out-of-flow-002__4","properties":[{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderRightColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderBottomColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"BorderLeftColor","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}},{"type":"MarginTop","data":{"px":5}},{"type":"MarginRight","data":{"px":5}},{"type":"MarginBottom","data":{"px":5}},{"type":"MarginLeft","data":{"px":5}},{"type":"Width","data":{"type":"length","original":{"v":6,"u":"CH"}}},{"type":"Hyphens","data":"AUTO"}],"text":"highway","meta":{"role":"ws-after","lang":"en","runs":[{"text":"high"},{"child":"hyphens__hyphens-out-of-flow-002__4__0"},{"text":"way"}]}},{"id":"hyphens__hyphens-out-of-flow-002__4__0-290","name":"hyphens__hyphens-out-of-flow-002__4__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"slot":{"parent":"wpt__css-text__hyphens__hyphens-out-of-flow-002__4-289"},"text":"abspos","meta":{"sourceTag":"span","lang":"en"}}]}"""
        // wave52-ship per-test IR, VERBATIM (minified): CSS2/abspos/hypothetical-inline-alone-on-second-line host __1 + both members.
        private val HYPOTHETICAL_LINE2_HOST = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006","name":"wpt__CSS2__abspos__hypothetical-inline-alone-on-second-line__1","properties":[{"type":"PaddingLeft","data":{"px":100}}],"text":"Line 1","meta":{"sourceTag":"span","runs":[{"text":"Line 1"},{"child":"abspos__hypothetical-inline-alone-on-second-line__1__0"},{"text":" "},{"child":"abspos__hypothetical-inline-alone-on-second-line__1__1"}]}},{"id":"abspos__hypothetical-inline-alone-on-second-line__1__0-007","name":"abspos__hypothetical-inline-alone-on-second-line__1__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"abspos__hypothetical-inline-alone-on-second-line__1__1-008","name":"abspos__hypothetical-inline-alone-on-second-line__1__1","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"PaddingLeft","data":{"px":100}}],"slot":{"parent":"wpt__css2__abspos__hypothetical-inline-alone-on-second-line__1-006"},"text":"Line 2","meta":{"sourceTag":"span"}}]}"""
        // wave52-ship per-test IR, VERBATIM (minified): css-values/ch-unit-001 host __2 + its abspos member.
        private val CH_UNIT_001_HOST = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-values__ch-unit-001__2-168","name":"wpt__css-values__ch-unit-001__2","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Color","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}},{"type":"Position","data":"RELATIVE"},{"type":"Height","data":{"type":"length","original":{"v":10,"u":"CH"}}},{"type":"Width","data":"auto"},{"type":"Float","data":"LEFT"}],"text":"00000","meta":{"runs":[{"child":"ch-unit-001__2__0"},{"text":"00000"}]}},{"id":"ch-unit-001__2__0-169","name":"ch-unit-001__2__0","properties":[{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Top","data":{"px":0}},{"type":"Bottom","data":{"px":0}},{"type":"Position","data":"ABSOLUTE"},{"type":"Width","data":{"type":"length","original":{"v":5,"u":"CH"}}}],"slot":{"parent":"wpt__css-values__ch-unit-001__2-168"},"meta":{"sourceTag":"span"}}]}"""
        // wave52-ship per-test IR, VERBATIM (minified): CSS2/abspos/static-inside-inline-001 nested host __2__0 (own slot dropped) + its member.
        private val STATIC_INSIDE_INLINE_001_HOST = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"abspos__static-inside-inline-001__2__0-022","name":"abspos__static-inside-inline-001__2__0","properties":[{"type":"LineHeight","data":{"original":{"type":"length","px":100}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0,"a":0},"original":"transparent"}}],"text":"X","meta":{"sourceTag":"span","runs":[{"child":"abspos__static-inside-inline-001__2__0__0"},{"text":" X"}]}},{"id":"abspos__static-inside-inline-001__2__0__0-023","name":"abspos__static-inside-inline-001__2__0__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"BackgroundColor","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"Width","data":{"type":"length","px":100}},{"type":"Height","data":{"type":"length","px":100}}],"slot":{"parent":"abspos__static-inside-inline-001__2__0-022"}}]}"""

        // tools/titan/runs/wave43-final/sections/css-text-decor/per-test-ir/
        // wpt__css-text-decor__text-decoration-inset-014.json — the runs host
        // and its <u> child, verbatim (host's dangling slot removed).
        private val INSET_014_HOST = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"text-decoration-inset-014__1__0-110","name":"text-decoration-inset-014__1__0","properties":[{"type":"Position","data":"ABSOLUTE"},{"type":"FontFamily","data":["monospace"]},{"type":"Width","data":{"type":"length","original":{"v":16,"u":"CH"}}}],"text":"the fox","meta":{"sourceTag":"h1","runs":[{"text":"the "},{"child":"text-decoration-inset-014__1__0__0"},{"text":" fox"}]}},{"id":"text-decoration-inset-014__1__0__0-111","name":"text-decoration-inset-014__1__0__0","properties":[{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BoxDecorationBreak","data":"CLONE"}],"slot":{"parent":"text-decoration-inset-014__1__0-110"},"text":"ultra-quick brown","meta":{"sourceTag":"u"}}]}"""

        // tools/titan/runs/wave46-final/sections/css-overflow/per-test-ir/
        // wpt__css-overflow__line-clamp__block-ellipsis-004.json — verbatim
        // (wave 47, lane Z6: the styled-span + br ring's measured victim).
        private val BLOCK_ELLIPSIS_004 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061","name":"wpt__css-overflow__line-clamp__block-ellipsis-004__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}}],"text":"Line 1 Line 2","meta":{"runs":[{"text":"Line 1"},{"child":"line-clamp__block-ellipsis-004__0__0"},{"text":" Line 2"},{"child":"line-clamp__block-ellipsis-004__0__1"},{"text":" "},{"child":"line-clamp__block-ellipsis-004__0__2"}]}},{"id":"line-clamp__block-ellipsis-004__0__0-062","name":"line-clamp__block-ellipsis-004__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-004__0__1-063","name":"line-clamp__block-ellipsis-004__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-004__0__2-064","name":"line-clamp__block-ellipsis-004__0__2","properties":[{"type":"Color","data":{"srgb":{"r":0.5019607843137255,"g":0,"b":0.5019607843137255},"original":"purple"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"},{"type":"FontSize","data":{"original":{"type":"length","original":{"v":1.5,"u":"EM"}}}},{"type":"BorderTopWidth","data":{"px":2}},{"type":"BorderRightWidth","data":{"px":2}},{"type":"BorderBottomWidth","data":{"px":2}},{"type":"BorderLeftWidth","data":{"px":2}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-004__0-061"},"text":"Line 3 Line 4","meta":{"sourceTag":"span","runs":[{"text":"Line 3"},{"child":"line-clamp__block-ellipsis-004__0__2__0"},{"text":" Line 4"}]}},{"id":"line-clamp__block-ellipsis-004__0__2__0-065","name":"line-clamp__block-ellipsis-004__0__2__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"line-clamp__block-ellipsis-004__0__2-064"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""

        // tools/titan/runs/wave48-cal/sections/css-text-decor/per-test-ir/
        // wpt__css-text-decor__text-decoration-subelements-002.json — the
        // two `div.test` runs hosts + their subtrees, verbatim (wave 48,
        // lane W4: the UA-styled + nested-glyph rings' measured victim);
        // the hosts' slots are removed so they compose as roots.
        private val SUBELEMENTS_002_HOSTS = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"text-decoration-subelements-002__1__0__0-255","name":"text-decoration-subelements-002__1__0__0","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]},{"type":"Position","data":"ABSOLUTE"},{"type":"WhiteSpace","data":"NOWRAP"}],"text":"Einstein said that .","meta":{"runs":[{"text":"Einstein said that "},{"child":"text-decoration-subelements-002__1__0__0__0"},{"text":"."}]}},{"id":"text-decoration-subelements-002__1__0__0__0-256","name":"text-decoration-subelements-002__1__0__0__0","properties":[],"slot":{"parent":"text-decoration-subelements-002__1__0__0-255"},"text":"e = mc","meta":{"sourceTag":"i","runs":[{"text":"e = mc"},{"child":"text-decoration-subelements-002__1__0__0__0__0"}]}},{"id":"text-decoration-subelements-002__1__0__0__0__0-257","name":"text-decoration-subelements-002__1__0__0__0__0","properties":[],"slot":{"parent":"text-decoration-subelements-002__1__0__0__0-256"},"text":"2","meta":{"sourceTag":"sup"}},{"id":"text-decoration-subelements-002__1__1__0-259","name":"text-decoration-subelements-002__1__1__0","properties":[{"type":"TextDecorationLine","data":["UNDERLINE"]},{"type":"Position","data":"ABSOLUTE"},{"type":"WhiteSpace","data":"NOWRAP"}],"text":"Is ever true for n > 2.","meta":{"runs":[{"text":"Is "},{"child":"text-decoration-subelements-002__1__1__0__0"},{"text":" ever true for n > 2."}]}},{"id":"text-decoration-subelements-002__1__1__0__0-260","name":"text-decoration-subelements-002__1__1__0__0","properties":[],"slot":{"parent":"text-decoration-subelements-002__1__1__0-259"},"text":"a + b = c","meta":{"sourceTag":"i","runs":[{"text":"a"},{"child":"text-decoration-subelements-002__1__1__0__0__0"},{"text":" + b"},{"child":"text-decoration-subelements-002__1__1__0__0__1"},{"text":" = c"},{"child":"text-decoration-subelements-002__1__1__0__0__2"}]}},{"id":"text-decoration-subelements-002__1__1__0__0__0-261","name":"text-decoration-subelements-002__1__1__0__0__0","properties":[],"slot":{"parent":"text-decoration-subelements-002__1__1__0__0-260"},"text":"n","meta":{"sourceTag":"sup","role":"ws-after"}},{"id":"text-decoration-subelements-002__1__1__0__0__1-262","name":"text-decoration-subelements-002__1__1__0__0__1","properties":[],"slot":{"parent":"text-decoration-subelements-002__1__1__0__0-260"},"text":"n","meta":{"sourceTag":"sup","role":"ws-after"}},{"id":"text-decoration-subelements-002__1__1__0__0__2-263","name":"text-decoration-subelements-002__1__1__0__0__2","properties":[],"slot":{"parent":"text-decoration-subelements-002__1__1__0__0-260"},"text":"n","meta":{"sourceTag":"sup"}}]}"""

        // tools/titan/runs/wave48-cal/sections/css-text-decor/per-test-ir/
        // wpt__css-text-decor__text-decoration-inset-005.json — the <u>
        // runs host + its sup/sub children, verbatim (wave 48, lane W4;
        // the u's slot removed so it composes as a root).
        private val INSET_005_U_HOST = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"text-decoration-inset-005__1__0__0-070","name":"text-decoration-inset-005__1__0__0","properties":[{"type":"TextDecorationColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}}],"text":"ultra- bn","meta":{"sourceTag":"u","runs":[{"text":"ultra-"},{"child":"text-decoration-inset-005__1__0__0__0"},{"text":" b"},{"child":"text-decoration-inset-005__1__0__0__1"},{"text":"n"}]}},{"id":"text-decoration-inset-005__1__0__0__0-071","name":"text-decoration-inset-005__1__0__0__0","properties":[],"slot":{"parent":"text-decoration-inset-005__1__0__0-070"},"text":"quick","meta":{"sourceTag":"sup","role":"ws-after"}},{"id":"text-decoration-inset-005__1__0__0__1-072","name":"text-decoration-inset-005__1__0__0__1","properties":[],"slot":{"parent":"text-decoration-inset-005__1__0__0-070"},"text":"row","meta":{"sourceTag":"sub"}}]}"""

        // …/wpt__css-overflow__line-clamp__block-ellipsis-002.json — verbatim
        // (wave 47, lane Z6: the PASSING text-and-br-only shape the
        // br-stacked-equivalent rule protects).
        private val BLOCK_ELLIPSIS_002 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-002__0-054","name":"wpt__css-overflow__line-clamp__block-ellipsis-002__0","properties":[{"type":"LineClamp","data":{"type":"lines","count":3}},{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0.5019607843137255},"original":"teal"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}},{"type":"FontStyle","data":"italic"}],"text":"Line 1 Line 2 Line 3 Line 4","meta":{"runs":[{"text":"Line 1"},{"child":"line-clamp__block-ellipsis-002__0__0"},{"text":" Line 2"},{"child":"line-clamp__block-ellipsis-002__0__1"},{"text":" Line 3"},{"child":"line-clamp__block-ellipsis-002__0__2"},{"text":" Line 4"}]}},{"id":"line-clamp__block-ellipsis-002__0__0-055","name":"line-clamp__block-ellipsis-002__0__0","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":0}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-002__0-054"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-002__0__1-056","name":"line-clamp__block-ellipsis-002__0__1","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-002__0-054"},"meta":{"sourceTag":"br","role":"line-break"}},{"id":"line-clamp__block-ellipsis-002__0__2-057","name":"line-clamp__block-ellipsis-002__0__2","properties":[{"type":"Width","data":{"type":"length","px":0}},{"type":"Height","data":{"type":"length","px":20}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-002__0-054"},"meta":{"sourceTag":"br","role":"line-break"}}]}"""
    }

    // ── Wave 50 (lane B9) — the HANGING-WHITESPACE ring ──────────────────

    @Test
    fun `block-ellipsis-032 - a whitespace-only member carries its white-space and band`() {
        // block-ellipsis-032's first clamp box, VERBATIM off
        // wave49-final/sections/css-overflow/per-test-ir (host __1 and its
        // two members kept; the sibling boxes __2/__3 are byte-identical
        // copies with a different text-align, and the leading <p> is
        // unrelated). Its `<span class=hangs>` carries `white-space:
        // pre-wrap` + `background-color: red` over eight spaces — the two
        // properties that bailed the whole fold before this ring, leaving
        // Android painting "This text is" alone and discarding the green
        // member and "Clamped" under the 1-line cap (android-ref 0.9451 f;
        // the ref paints "This text is left-aligned…").
        val host = root(BLOCK_ELLIPSIS_032, 0)
        val outcome = foldOf(host)
        assertTrue("the hanging-whitespace member must fold: $outcome", outcome is InlineRunFold.Outcome.Folded)
        val folded = outcome as InlineRunFold.Outcome.Folded
        // The merged paragraph keeps the eight PRESERVED spaces verbatim
        // (css-text-3 §3: `pre-wrap` preserves them) — collapsing them
        // would move the soft wrap opportunity the clamp breaks at.
        assertEquals("This text is left-aligned        Clamped", folded.text)
        // Two spans: the green bold member, then the red band over the
        // eight spaces (member index order).
        assertEquals(2, folded.spans.size)
        val band = folded.spans[1]
        assertEquals(25, band.start)
        assertEquals(33, band.end)
        assertEquals(InlineSpanRing.Ink(1f, 0f, 0f, 1f), band.style.background)
        // The band member paints no glyphs, so it contributes no ink
        // attribution beyond the background.
        assertNull(band.style.ink)
    }

    @Test
    fun `a glyph-bearing member still refuses white-space`() {
        // `white-space` rides only on a glyph-less member: a paragraph lays
        // out under ONE white-space mode. Its background rides since waves
        // 56 / 57 (BlockCaretBandTest, LinkBackgroundTest).
        val ws = listOf(IRProperty("WhiteSpace", JsonPrimitive("PRE_WRAP")))
        assertEquals(
            InlineSpanRing.Admission.Refused("member-prop:WhiteSpace"),
            InlineSpanRing.admit("span", ws, emptyList(), glyphless = false),
        )
    }

    @Test
    fun `a collapsing white-space keyword refuses even on a glyph-less member`() {
        // `normal` / `nowrap` / `pre-line` collapse a space run to ONE
        // space (css-text-3 §4.1.1 — `pre-line` keeps segment breaks only;
        // wave 52 skeptic S3); the fold appends the member's text verbatim,
        // so admitting them would paint a run CSS collapses away.
        // MUTATION PROOF (executed 2026-10-05, lane L9 fix pass,
        // mutations-s3-compose.result.json): with "pre-line" put back into
        // the preserving arm this test fails; restored byte-exact.
        for (kw in listOf("NORMAL", "NOWRAP", "PRE_LINE")) {
            val p = listOf(IRProperty("WhiteSpace", JsonPrimitive(kw)))
            assertEquals(
                InlineSpanRing.Admission.Refused("member-prop:WhiteSpace-collapsing"),
                InlineSpanRing.admit("span", p, emptyList(), glyphless = true),
            )
        }
    }

    /** block-ellipsis-032's first clamp box, verbatim (minified). */
    private val BLOCK_ELLIPSIS_032 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-overflow__line-clamp__block-ellipsis-032.tentative__1-116","name":"wpt__css-overflow__line-clamp__block-ellipsis-032.tentative__1","properties":[{"type":"LineClamp","data":{"type":"lines","count":1}},{"type":"BorderTopWidth","data":{"px":1}},{"type":"BorderRightWidth","data":{"px":1}},{"type":"BorderBottomWidth","data":{"px":1}},{"type":"BorderLeftWidth","data":{"px":1}},{"type":"BorderTopStyle","data":"SOLID"},{"type":"BorderRightStyle","data":"SOLID"},{"type":"BorderBottomStyle","data":"SOLID"},{"type":"BorderLeftStyle","data":"SOLID"},{"type":"BorderTopColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderRightColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderBottomColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BorderLeftColor","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"FontFamily","data":["monospace"]},{"type":"MarginBottom","data":{"original":{"v":1,"u":"EM"}}},{"type":"Width","data":{"type":"length","original":{"v":29,"u":"CH"}}}],"text":"This text is Clamped","meta":{"role":"ws-after","runs":[{"text":"This text is "},{"child":"line-clamp__block-ellipsis-032.tentative__1__0"},{"child":"line-clamp__block-ellipsis-032.tentative__1__1"},{"text":"Clamped"}]}},{"id":"line-clamp__block-ellipsis-032.tentative__1__0-117","name":"line-clamp__block-ellipsis-032.tentative__1__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0.5019607843137255,"b":0},"original":"green"}},{"type":"FontWeight","data":{"weight":700,"original":"bold"}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-032.tentative__1-116"},"text":"left-aligned","meta":{"sourceTag":"span"}},{"id":"line-clamp__block-ellipsis-032.tentative__1__1-118","name":"line-clamp__block-ellipsis-032.tentative__1__1","properties":[{"type":"WhiteSpace","data":"PRE_WRAP"},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":0,"b":0},"original":"red"}}],"slot":{"parent":"wpt__css-overflow__line-clamp__block-ellipsis-032.tentative__1-116"},"text":"        ","meta":{"sourceTag":"span"}}]}"""

    // ── Wave 52 (lane L9) — `hanging-punctuation` is an INERT member prop ──
    //
    // MUTATION PROOF (executed 2026-10-05, lane L9, mutate.py M1 —
    // tools/titan/results/wave52-inline-run-wall/mutations-compose.result
    // .json): with the `"HangingPunctuation" ->` arm removed from
    // InlineSpanRing.admit both tests below fail (the fold bails with
    // `member-prop:HangingPunctuation`, the ring refuses with it); the arm
    // restored byte-exact (sha256-verified), both pass.

    @Test
    fun `hanging-punctuation-inline-001 - the LAST span folds onto the line as a plain member`() {
        // css-text/hanging-punctuation/hanging-punctuation-inline-001,
        // VERBATIM off wave51-fix/sections/css-text/per-test-ir (the whole
        // document — roots [0] instruction <p>, [1] the blue reference div,
        // [2] the orange 4em runs host + its `<span>` member). The member's
        // ONE property is `HangingPunctuation=["LAST"]`, which the wave-44
        // gate refused (`member-prop:HangingPunctuation`) — so the `」` was
        // rendered as its OWN stacked block in the default ink (android-ref
        // 0.9495 f: a separate black line under the orange `字字字字`; ios
        // P 0.9756 with the same wrong render). css-text-3 §8.3 makes the
        // property a line-end behaviour of the glyph, unimplemented on both
        // natives, so the folded line is strictly more faithful.
        val host = root(HANGING_PUNCTUATION_INLINE_001, 2)
        val outcome = foldOf(host)
        assertTrue("the hanging-punctuation member must fold: $outcome", outcome is InlineRunFold.Outcome.Folded)
        val folded = outcome as InlineRunFold.Outcome.Folded
        // ONE paragraph: the four ideographs and the closing bracket — the
        // exact glyphs of the blue reference div above it, which the ref
        // paints identically (the test's own pass condition).
        assertEquals("字字字字」", folded.text)
        // The member carries NO paint attribution (plain style) but the ring
        // NAMES the un-hung punctuation as a stated loss, so the seam logs
        // it — one span records exactly that, over the `」` alone.
        assertEquals(1, folded.spans.size)
        val span = folded.spans[0]
        assertTrue("the member paints nothing of its own", span.style.isPlain)
        assertEquals(listOf("hanging-punctuation(last)"), span.statedLossTypes)
        assertEquals(4, span.start)
        assertEquals(5, span.end)
        // Nothing else changed hands: no member hyphens, no dropped empties.
        assertEquals(0, folded.droppedEmptyMembers)
    }

    @Test
    fun `hanging-punctuation is admitted as inert on any glyph member, keywords named`() {
        // The ring's own verdict, independent of the fold: the property
        // never refuses, paints nothing, and the loss label carries the
        // wire keywords lowercased (`first`/`last`/`allow-end`/`force-end`,
        // css-text-3 §8.3) so logcat can tell the variants apart.
        val last = listOf(IRProperty("HangingPunctuation", Json.parseToJsonElement("""["LAST"]""")))
        assertEquals(
            InlineSpanRing.Admission.Admitted(InlineSpanRing.PLAIN, listOf("hanging-punctuation(last)")),
            InlineSpanRing.admit("span", last, emptyList()),
        )
        val both = listOf(IRProperty("HangingPunctuation", Json.parseToJsonElement("""["FIRST","ALLOW_END"]""")))
        assertEquals(
            InlineSpanRing.Admission.Admitted(InlineSpanRing.PLAIN, listOf("hanging-punctuation(first,allow_end)")),
            InlineSpanRing.admit("span", both, emptyList()),
        )
        // A bare `none` keyword is the initial value — still inert, still named.
        val none = listOf(IRProperty("HangingPunctuation", JsonPrimitive("none")))
        assertEquals(
            InlineSpanRing.Admission.Admitted(InlineSpanRing.PLAIN, listOf("hanging-punctuation(none)")),
            InlineSpanRing.admit("span", none, emptyList()),
        )
        // The stated loss composes with the border loss (one entry each).
        val bordered = last + listOf(
            IRProperty("BorderTopStyle", JsonPrimitive("SOLID")),
            IRProperty("BorderTopWidth", Json.parseToJsonElement("""{"px":1}""")),
        )
        val admitted = InlineSpanRing.admit("span", bordered, emptyList()) as InlineSpanRing.Admission.Admitted
        assertEquals(
            listOf("border-box-ink(BorderTopStyle,BorderTopWidth)", "hanging-punctuation(last)"),
            admitted.statedLossTypes,
        )
    }

    // ── Wave 52 (lane L9, F4) — the clamp's hidden tail in the alignment ──
    //
    // MUTATION PROOF (executed 2026-10-05, lane L9, mutate.py M8 —
    // mutations-compose.result.json): with `?: clampedAlignment(...)`
    // removed from InlineSpanRing.alignment both tests below fail (null
    // returned). Restored byte-exact, sha256-verified.

    @Test
    fun `the clamp-trimmed 032 paragraph still aligns - the members keep their ranges`() {
        // block-ellipsis-032's fold string (InlineRunFold's merged text,
        // pinned above) against the display string a drawn-marker
        // `line-clamp: 1` produces at 29ch once the run is pre-broken and
        // trimmed (GreedyLineBreaker.clampLines): the kept line plus the
        // UA ellipsis. Before wave 52 nothing appended "…", so the walk had
        // no such shape to explain; with F4 it must, or the green bold
        // member would lose its style under the seam's un-styled fallback.
        val original = "This text is left-aligned        Clamped"
        val map = InlineSpanRing.alignment(original, "This text is left-aligned…")
        assertNotNull("the clamp's hidden tail must align", map)
        map!!
        // The green bold member [13, 25) keeps its exact range.
        assertEquals(13, map[13])
        assertEquals(25, map[25])
        // The red pre-wrap band [25, 33) is hidden with the tail: an empty
        // range, so InlineSpanContent skips it — no red can paint.
        assertEquals(25, map[33])
        // `Clamped` is hidden too; the end sentinel stops BEFORE the marker
        // (the marker is the block container's, css-overflow-4 §4.2).
        assertEquals(25, map[original.length])
    }

    @Test
    fun `the clamp tail composes with the pre-break and refuses unexplained surgery`() {
        // A multi-line fired run: the last kept line lost a word to the fit
        // test ("cc dd…" overflowed, so `dd` was hidden).
        val map = InlineSpanRing.alignment("aa bb cc dd ee", "aa bb\ncc…")!!
        assertEquals(5, map[5])   // the space that became the line break
        assertEquals(6, map[6])   // `cc` verbatim on line 2
        assertEquals(8, map[8])   // the separator before the hidden `dd`
        assertEquals(8, map[11])  // `dd ee` hidden onto the marker's offset
        assertEquals(8, map[14])  // end sentinel = the kept prefix's length
        // A trailing "…" does not make arbitrary surgery alignable.
        assertNull(InlineSpanRing.alignment("abc", "xyz…"))
        // And a non-clamped rewrite is still refused exactly as before.
        assertNull(InlineSpanRing.alignment("abc", "ABC"))
    }

    /** hanging-punctuation-inline-001, the whole document, verbatim (minified). */
    private val HANGING_PUNCTUATION_INLINE_001 = """{"irVersion":2,"minReaderVersion":2,"components":[{"id":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-001__0-164","name":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-001__0","properties":[],"text":"Test passes if the orange and blue pieces of text are laid out identically.","meta":{"sourceTag":"p","lang":"en"}},{"id":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-001__1-165","name":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-001__1","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":1},"original":"blue"}}],"text":"字字字字」","meta":{"role":"ws-after","lang":"en"}},{"id":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-001__2-166","name":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-001__2","properties":[{"type":"FontSize","data":{"original":{"type":"length","original":{"v":2,"u":"EM"}}}},{"type":"Width","data":{"type":"length","original":{"v":4,"u":"EM"}}},{"type":"Color","data":{"srgb":{"r":1,"g":0.6470588235294118,"b":0},"original":"orange"}}],"text":"字字字字","meta":{"lang":"en","runs":[{"text":"字字字字"},{"child":"hanging-punctuation__hanging-punctuation-inline-001__2__0"}]}},{"id":"hanging-punctuation__hanging-punctuation-inline-001__2__0-167","name":"hanging-punctuation__hanging-punctuation-inline-001__2__0","properties":[{"type":"HangingPunctuation","data":["LAST"]}],"slot":{"parent":"wpt__css-text__hanging-punctuation__hanging-punctuation-inline-001__2-166"},"text":"」","meta":{"sourceTag":"span","lang":"en"}}]}"""

}
