// typography/inline — wave 47 (lane Z6): the STYLED-SPAN RING, the third
// breach in the inline-run wall. Waves 44/45 fold text-and-plain-span
// hosts into one paragraph but bail the moment a member carries live
// styling — the folded string is one uniform style. Measured victims
// (wave46-final, browser-ref SSIM): css-overflow/block-ellipsis-004/005/
// 006 (a bold-italic-1.5em bordered <span> member renders as a
// full-width block on iOS — ios-ref 0.8997/0.9093 — and vanishes under
// the clamp on Android — android-ref 0.9767/0.9761) and css-text-decor/
// text-decoration-inset-014 (an underlined <u> member stacks on its own
// line — android-ref 0.9302 / ios-ref 0.9317). This module answers, for
// ONE glyph-bearing member, "which styling can ride the fold as a
// per-range span attribution?" — and maps the fold's ranges through the
// leaf pipeline's string surgery. InlineRunFold plants the ranges;
// InlineSpanContent turns them into Compose SpanStyle overlays.
package com.styleconverter.runtime.typography.inline

// The typed IR property bag the admission gate classifies (pure data).
import com.styleconverter.runtime.core.ir.IRProperty
// The shared wire-value readers — one parse per shape, never re-derived.
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.GlyphInk
// Wire JSON access for the FontSize / decoration-list shapes below.
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * InlineSpanRing — the styling a folded member may carry per-range.
 *
 * ## The CSS model
 * An inline box's own `color` / `font-*` / `text-decoration-*` apply to
 * exactly its glyphs inside the shared inline formatting context
 * (CSS 2.1 §9.4.2; css-text-decor-3 §2.1 propagates a decoration over
 * the box's own inline content). One paragraph with per-range character
 * styles IS that model — Compose's AnnotatedString SpanStyle ranges and
 * SwiftUI's concatenated per-segment Texts both express it natively, so
 * the fold no longer needs to refuse a styled member: it records the
 * member's range in the merged string and this ring's typed [Style].
 *
 * ## What is admitted (and what still refuses, loudly)
 *   • Color — SpanStyle color over the member range.
 *   • FontSize — px directly; em/% resolve against the PARAGRAPH's
 *     resolved size at the seam (css-values-4 §6.1.1: em on font-size
 *     resolves against the inherited size — the fold host IS the parent);
 *     rem against the 16px root the harness pins. Any other unit refuses
 *     (no static base — never forge one).
 *   • FontWeight / FontStyle — SpanStyle weight / italic.
 *   • TextDecorationLine / Color / Style / Thickness and
 *     TextUnderlineOffset — admitted since wave 57 (lane L3): the paragraph
 *     paints each member's line itself, in its own colour and place
 *     ([MemberDecorationLines]). Before, the platform's span underline drew
 *     it in the text colour, so a line of another colour refused.
 *   • Border longhands — a STATED LOSS: a styled member's border box
 *     (block-ellipsis-004's `border: 2px solid blue` around "Line 3
 *     Line 4") cannot be painted by a character-style ring. It is
 *     admitted — the fold's paragraph geometry beats the stacked
 *     fallback's full-width block box by the measured margins above —
 *     and reported via [Admitted.statedLossTypes] so the seam leaves the
 *     no-silent-fallthrough breadcrumb.
 *   • BoxDecorationBreak — fragments a box paint this ring does not
 *     paint (only meaningful for the border loss above); admitted as
 *     inert alongside it.
 * Everything else refuses with the property named, exactly like the
 * wave-44 member gate (`member-prop:<type>` in the fold's bail).
 *
 * Pure Kotlin (no Compose imports) so the JVM suite pins admission and
 * remap on the verbatim wave46-final wire payloads without a device.
 */
object InlineSpanRing {

    /** Normalized sRGB 0..1 floats — the IR's own color space (the same
     *  shape InlineAtomRing.Paint.Concrete carries, kept Compose-free so
     *  the fold stays pure). */
    data class Ink(val r: Float, val g: Float, val b: Float, val a: Float)

    /** Wave 48 (lane W4) — a `sup`/`sub` member's UA baseline shift
     *  (HTML rendering §15.3.4: `sup { vertical-align: super }`,
     *  `sub { vertical-align: sub }`). Blink resolves the two keywords in
     *  LayoutBoxModelObject::VerticalPosition as PIXELS off the PARENT's
     *  computed font-size — super raises by size/3 + 1, sub lowers by
     *  size/5 + 1 — verified against the frozen subelements-002 ref
     *  (parent 32px → predicted raise 11.67px, measured ≈12px; the
     *  member's OWN size would predict 9.9px, clearly off). The parent's
     *  size is carried here in the same px-or-paragraph-factor encoding
     *  the font-size fields use, so the seam can resolve it exactly. */
    data class VerticalShift(
        /** true = super (raise), false = sub (lower). */
        val up: Boolean,
        /** The PARENT box's absolute size in px, when the enclosing
         *  member declared one — else null. */
        val parentPx: Float? = null,
        /** Else the parent's size as a factor of the paragraph's resolved
         *  size (1.0 for a direct member — its parent IS the paragraph). */
        val parentEm: Float = 1f,
        /** Wave 58 (L10): a declared `vertical-align` LENGTH in px (positive
         *  raises), or null. Replaces the keyword rule in [shiftPx]. */
        val lengthPx: Float? = null,
        /** Else the declared length as a factor of the paragraph's size. */
        val lengthEm: Float? = null,
    )

    /** One member's admitted span attribution. Every field null/false =
     *  [PLAIN]: the member folds exactly like a wave-44 policy-only span
     *  and no span overlay is emitted for it. */
    data class Style(
        /** The member's own `color`, or null = inherit the paragraph's. */
        val ink: Ink? = null,
        /** Absolute font-size in px (px/pt/keyword wires), if declared. */
        val fontSizePx: Float? = null,
        /** Relative font-size FACTOR (em / % / smaller / larger wires) —
         *  multiplied against the paragraph's resolved size at the seam
         *  (the fold host is the CSS parent, css-values-4 §6.1.1). */
        val fontSizeEm: Float? = null,
        /** Numeric weight 100..900 (the wire is pre-normalized). */
        val fontWeight: Int? = null,
        /** css-fonts-4 §2.2 italic/oblique — SpanStyle Italic. */
        val italic: Boolean = false,
        /** Underline: `text-decoration-line: underline` or the UA `<u>`
         *  rule (HTML rendering §15.3.3 `u { text-decoration: underline }`
         *  — the one UA ink this ring models, which is why `u` joins the
         *  styled tag ring while em/strong/… stay out). */
        val underline: Boolean = false,
        /** `text-decoration-line: line-through`. */
        val lineThrough: Boolean = false,
        /** Wave 48 (lane W4): the `sup`/`sub` UA baseline shift, or null
         *  for every horizontal member — the pre-wave-48 shapes all carry
         *  null, so [PLAIN] comparisons are untouched by construction. */
        val shift: VerticalShift? = null,
        /** Wave 50 (lane B9, the HANGING-WHITESPACE ring): the member's own
         *  `background-color`, first admitted for a GLYPH-LESS member, since
         *  waves 56 / 57 for every member (see [admit]) — a solid band
         *  behind its advance width, which
         *  SpanStyle.background and AttributedString.backgroundColor both
         *  express per-range. Null for every pre-wave-50 shape, so [PLAIN]
         *  comparisons are untouched by construction. */
        val background: Ink? = null,
        /** Wave 59 (lane L3): the member is drawn in the monospaced face
         *  (a `<code>`: PhraseMember). */
        val mono: Boolean = false,
        /** Wave 59: the height of an empty inline-block that stands here on the
         *  baseline ([LineStrut]); it paints nothing and makes the line taller. */
        val strutPx: Float? = null,
        /** Wave 60: letter spacing, small capitals, family and line-height of the
         *  member's own (MemberTextStyle). */
        val own: MemberTextStyle.Values = MemberTextStyle.Values(),
        /** Wave 60: the gradient seen in the member's letters (`background-clip: text`). */
        val letters: LetterGradient? = null,
    ) {
        /** True when no attribute differs from plain inherited text. */
        val isPlain: Boolean get() = this == PLAIN
    }

    /** The no-attribution instance ([Style.isPlain]'s comparand). */
    val PLAIN = Style()

    /** The admission verdict for one glyph-bearing member. */
    sealed interface Admission {
        /** The member folds; [statedLossTypes] names any box ink the ring
         *  consciously drops (border longhands) for the seam's log. */
        data class Admitted(val style: Style, val statedLossTypes: List<String>) : Admission
        /** Outside the ring — the fold bails with this reason verbatim. */
        data class Refused(val reason: String) : Admission
    }

    // The border-box longhands a styled member may carry as a STATED loss
    // (see the class banner). Colors are already paint-inert without a
    // style (css-backgrounds-3 §3.2) and become part of the same stated
    // loss when a style+width pair makes the box real.
    private val BORDER_LOSS_TYPES = setOf(
        "BorderTopStyle", "BorderRightStyle", "BorderBottomStyle", "BorderLeftStyle",
        "BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth",
    )
    private val BORDER_COLOR_TYPES = setOf(
        "BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor",
    )

    /** Name of the stated loss of a border no MemberBox paints. */
    const val BORDER_LOSS = "border-box-ink"

    /** Wave 48 (lane W4) — the UA-ITALIC family (HTML rendering §15.3.4:
     *  `cite, dfn, em, i, var { font-style: italic }`). Their one UA rule
     *  is a slant the span expresses exactly, so the whole family joins
     *  the ring together — admitting only the corpus-present `i` would be
     *  a carve-out, and the rule covers all five identically. */
    private val UA_ITALIC_TAGS = setOf("i", "em", "cite", "var", "dfn")

    /** Wave 48 (lane W4) — the UA-shifted pair (HTML rendering §15.3.4:
     *  `sub, sup { font-size: smaller }` plus the vertical-align super/sub
     *  keywords the [VerticalShift] banner derives). */
    private val UA_SHIFT_TAGS = setOf("sup", "sub")

    /** The glyph-member tags this ring styles: the wave-44 no-UA-ink trio,
     *  `u` (wave 47 — UA underline), and the wave-48 UA-italic +
     *  UA-shifted families whose UA rules the ring now models per-range.
     *  Wave 57 (L4 U4): `a` — nothing to seed, because a link's UA colour and
     *  underline depend on `href` and `:visited`, which only the producer
     *  sees; it writes them on the wire as ordinary declarations. */
    val STYLED_MEMBER_TAGS = setOf("span", "time", "data", "u", "a",
        // Wave 60, round 3: inline tags that look like a `<span>` (HTML §15.3.4).
        "label", "abbr", "output", "nobr", "font", "bdi") + UA_ITALIC_TAGS + UA_SHIFT_TAGS + PhraseMember.TAGS

    /**
     * Admit one glyph-bearing member's property bag, or refuse with the
     * first offending property named. `Hyphens` is skipped here — the
     * fold's adoption walk owns it (css-text-3 §5.3).
     *
     * @param tag the member's lowercased source tag (already checked
     *   against [STYLED_MEMBER_TAGS] by the fold).
     * @param properties the member's own wire property list.
     * @param hostProperties the host's inheritance-merged list — the
     *   effective-ink base for the TextDecorationColor equality gate.
     * @param glyphless true when the member's text is white space only.
     */
    fun admit(
        tag: String,
        properties: List<IRProperty>,
        hostProperties: List<IRProperty>,
        glyphless: Boolean = false,
        // Wave 58 (L10): true when the caller is the fold's own member arm,
        // which answers for side space (MemberSideSpace) and `unicode-bidi`
        // (MemberBidi) itself. Nested members keep the refusal.
        foldOwned: Boolean = false,
    ): Admission {
        // The UA <u> underline (HTML rendering §15.3.3) seeds the style.
        var ink: Ink? = null
        var sizePx: Float? = null
        var sizeEm: Float? = null
        var weight: Int? = null
        // Wave 48 (lane W4): the UA-italic family seeds the slant the
        // same way `u` seeds its underline (§15.3.4 — see UA_ITALIC_TAGS).
        var italic = tag in UA_ITALIC_TAGS
        var underline = tag == "u"
        var lineThrough = false
        // Wave 48 (lane W4): sup/sub seed the UA baseline shift for a
        // DIRECT member (parent = the paragraph, factor 1) — a nested
        // member's parent is rewritten by [composeNested].
        var shift = when (tag) {
            "sup" -> VerticalShift(up = true)
            "sub" -> VerticalShift(up = false)
            else -> null
        }
        // Whether the member DECLARED font-size — an author declaration
        // beats the sup/sub UA `font-size: smaller` seed (cascade origin
        // order, css-cascade-4 §6.1: author over user agent).
        var declaredFontSize = false
        // Wave 58 (L10): the member's declared `vertical-align`, if any.
        var align: MemberVerticalAlign.Value? = null
        // Wave 50 (lane B9) — a GLYPH-LESS member's own background band.
        var background: Ink? = null
        // Border longhands seen — reported as ONE stated loss when any
        // side actually paints (style keyword present; §3.2 initial none).
        var borderStyleSeen = false
        val losses = mutableListOf<String>()
        // Wave 52 (lane L9) — the member's `hanging-punctuation` keywords,
        // kept only to NAME the stated loss below (null = not declared).
        var hangingKeywords: String? = null
        // Wave 57 (L1) — the member paints an image behind its glyphs.
        var imageBehind = false
        // Wave 60: `-webkit-text-fill-color`, in place of `color` for the letters.
        var fill: Ink? = null
        // Wave 56 (L15 U2): a declaration that only restates the initial value
        // (static, 0px, `none`, transparent — the post-load extractor pins
        // them on every element) paints and moves nothing: InertInitialValue.
        // Wave 57 (L15 U6): a browser spelling / grammar marker is a line
        // of its own, and owns the decoration colour beside it (ErrorMarkerLine).
        val errorMarker = ErrorMarkerLine.of(properties)
        val read = properties.filterNot { InertInitialValue.holds(it) || (errorMarker != null && ErrorMarkerLine.owns(it)) }
        // Wave 59: `font-family` of a phrase tag, and the size step it brings.
        var mono = false
        val monoStep = if (PhraseMember.isMono(tag)) PhraseMember.sizeFactor(read.lastOrNull { it.type == "FontFamily" }, hostProperties) else 1f
        // Wave 60: what the line has anyway, what an inline box does not take, and the
        // text properties a span can carry are answered first.
        var own = MemberTextStyle.Values()
        val left = read.filter { prop ->
            when (val answer = MemberTextStyle.answer(prop, properties, tag, hostProperties, own)) {
                MemberTextStyle.Answer.Inert -> false
                is MemberTextStyle.Answer.Read -> { own = answer.values; false }
                is MemberTextStyle.Answer.Refused -> return Admission.Refused(answer.reason)
                null -> true
            }
        }
        for (prop in left) when (prop.type) {
            // Wave 60: read after the loop, with the background it clips.
            "BackgroundClip" -> if (!LetterGradient.isText(prop)) return Admission.Refused("member-prop:BackgroundClip")
            "Generic" -> fill = GlyphInk.of(listOf(prop), 16f)?.fill?.let { Ink(it.red, it.green, it.blue, it.alpha) }
                ?: return Admission.Refused("member-prop:Generic")
            "FontFamily" -> {
                if (!PhraseMember.isMono(tag) || !PhraseMember.namesMono(prop)) return Admission.Refused("member-prop:FontFamily")
                mono = true
            }
            // Paragraph policy — the fold's adoption walk owns it.
            "Hyphens" -> {}
            // The member's own text ink (css-color-4 §3.2).
            "Color" -> {
                ink = extractInk(prop.data)
                    ?: return Admission.Refused("member-prop:Color-unresolved")
            }
            // css-fonts-4 §2.5 — absolute px or a paragraph-relative factor.
            "FontSize" -> when (val size = extractFontSize(prop.data)) {
                is FontSizeValue.Px -> { sizePx = size.px; declaredFontSize = true }
                is FontSizeValue.Factor -> { sizeEm = size.factor; declaredFontSize = true }
                null -> return Admission.Refused("member-prop:FontSize-unresolved")
            }
            // css-fonts-4 §2.2 — the wire is pre-normalized 100..900.
            "FontWeight" -> {
                // Two wire shapes: `bold` is `{"weight":700,…}`, a number in the
                // source (`700`, and every computed style) is the bare number.
                weight = ((prop.data as? JsonObject)?.get("weight") ?: prop.data as? JsonPrimitive)
                    ?.jsonPrimitive?.intOrNull
                    ?: return Admission.Refused("member-prop:FontWeight-unresolved")
            }
            // css-fonts-4 §2.2 font-style — italic/oblique slant; a
            // declared `normal` RESETS the wave-48 UA-italic seed (author
            // over user agent, css-cascade-4 §6.1); anything else
            // (oblique with angle object…) refuses.
            "FontStyle" -> when (extractKeywordish(prop.data)) {
                "italic", "oblique" -> italic = true
                "normal" -> italic = false
                else -> return Admission.Refused("member-prop:FontStyle-unresolved")
            }
            // css-text-decor-3 §2.1 — the flags only record what is
            // declared; the line itself, `overline` included, is painted by
            // the paragraph (wave 57, lane L3).
            "TextDecorationLine" -> {
                val lines = extractDecorationLines(prop.data)
                    ?: return Admission.Refused("member-prop:TextDecorationLine-unresolved")
                for (line in lines) when (line) {
                    "underline" -> underline = true
                    "line-through" -> lineThrough = true
                    "none", "overline" -> {}
                    else -> return Admission.Refused("member-prop:TextDecorationLine:$line")
                }
            }
            // §2.2 — any colour rides: the paragraph's own painter draws the
            // member's line (wave 57, lane L3 — MemberDecorationLines).
            "TextDecorationColor" -> {
                extractInk(prop.data)
                    ?: return Admission.Refused("member-prop:TextDecorationColor-unresolved")
            }
            // Read by the same painter (css-text-decor-4 §2.3 to §2.5).
            "TextDecorationStyle", "TextDecorationThickness", "TextUnderlineOffset" -> {}
            // ── Wave 50 (lane B9) — the HANGING-WHITESPACE ring ────────
            // `white-space` is a PARAGRAPH policy: Compose lays the merged
            // string out under ONE mode, so a member cannot carry its own.
            // The single exception is a member with NO GLYPHS — its text is
            // white space and nothing else, so the keyword governs only how
            // that white space is processed, and the fold can honour it
            // exactly by appending the run verbatim (css-text-3 §3: `pre`,
            // `pre-wrap` and `break-spaces` PRESERVE spaces). `normal`,
            // `nowrap` and `pre-line` COLLAPSE the run to one space
            // (§4.1.1 — `pre-line` is `white-space-collapse: preserve-
            // breaks`, which keeps segment breaks only; wave 52 skeptic S3
            // corrected the wave-50 claim) — appending it verbatim would
            // paint 8 spaces where CSS paints 1, so those refuse rather
            // than lie.
            "WhiteSpace" -> {
                if (!glyphless) return Admission.Refused("member-prop:WhiteSpace")
                when (extractKeywordish(prop.data)?.replace('_', '-')) {
                    "pre", "pre-wrap", "break-spaces" -> {}
                    else -> return Admission.Refused("member-prop:WhiteSpace-collapsing")
                }
            }
            // A GLYPH-LESS member's `background-color` (css-backgrounds-3
            // §2.1) is a solid band over its advance width — the painting
            // area of an inline box is its content area (§2.11) —
            // expressible per-range as SpanStyle.background, which is why
            // it rides here while the ATOM ring still refuses it (an atom
            // has zero advance, so its band would paint nothing). STATED
            // APPROXIMATION: Compose paints the band over the range's
            // layout bounds, which follow the LINE height rather than the
            // font's content area, so a band on a line taller than its own
            // font is up to the leading taller than CSS's.
            // Wave 56 (lane L19) — a glyph-bearing member rides the same
            // way: `<span style="background: black">a</span>bc` is one line
            // with a box behind the "a" (the block-caret tests of css-ui),
            // and refusing it stacked "a" and "bc" as two full-width blocks.
            // Wave 57 (L4 U4) — also with nested members, or as one:
            // [composeNested] keeps the outer band behind the inner glyphs
            // (css-cascade/scope-visited, a painted link around a span).
            "BackgroundColor" -> {
                background = extractInk(prop.data)
                    ?: return Admission.Refused("member-prop:BackgroundColor-unresolved")
            }
            // css-break-4 §5 — fragments a box paint this ring does not
            // paint; inert alongside the border stated-loss below.
            "BoxDecorationBreak" -> {}
            // The fold hands them to the paragraph, which draws them (MemberEmphasis).
            "TextEmphasis", "TextEmphasisStyle", "TextEmphasisColor", "TextEmphasisPosition" -> {}
            // ── Wave 52 (lane L9) — `hanging-punctuation` is INERT ───────
            // css-text-3 §8.3: the property governs whether a punctuation
            // glyph at the START/END of a LINE hangs outside the line box —
            // a line-end behaviour of the member's own glyphs, not a paint
            // or a paragraph policy. Neither native implements it (parse-
            // only: TypographyExtractor's "CSS-Text-4 long tail" list on
            // Compose, UnsupportedRubyEmphasisExtractor on iOS), so the
            // STACKED block the wave-44 refusal produced — the member on
            // its own line, in the default ink — is less faithful than a
            // folded line that merely does not hang: the folded `」` keeps
            // its inherited ink and obeys UAX #14 LB13 (no break before a
            // closing bracket), exactly as web — which does not hang either
            // — paints it (`字字字` / `字」`, css-text/hanging-punctuation/
            // hanging-punctuation-inline-001 web P 0.9849). HONEST SCORE
            // NOTE: the ref HANGS the bracket (one line), and the lane's PNG
            // replay predicts the folded shape scores LOWER than the
            // stacked one on both natives (android 0.9495 → ≈0.945 f, ios
            // 0.9756 → ≈0.969 P — tools/titan/results/wave52-inline-run-
            // wall/replay.json): a correctness change, not a flip, gated by
            // the device A/B. The keyword list is kept so the un-hung
            // punctuation is a STATED loss in the seam's log (repo
            // no-silent-fallthrough), never a silent drop.
            "HangingPunctuation" -> {
                hangingKeywords = extractHangingKeywords(prop.data)
            }
            // The border box — a stated loss, not a refusal (banner).
            in BORDER_LOSS_TYPES -> {
                if (prop.type.endsWith("Style")) borderStyleSeen = true
                if (prop.type !in losses) losses += prop.type
            }
            // Paint-inert alone; folded into the border loss when styled.
            in BORDER_COLOR_TYPES -> {}
            // Wave 57 (L1): an image behind a few characters is no span
            // attribute. The line keeps its glyphs and ink and the image is a
            // STATED loss, like the border: the refusal broke the line in two
            // (css-pseudo/first-letter-background-image).
            "BackgroundImage" -> imageBehind = true
            // Wave 58 (L10): a declared `vertical-align`; resolved after the
            // loop, once the member's own size is known.
            "VerticalAlign" -> {
                align = MemberVerticalAlign.of(prop.data)
                    ?: return Admission.Refused("member-prop:VerticalAlign")
            }
            // Wave 58 (L10): the fold's member arm answers for these itself.
            "UnicodeBidi" -> {
                if (!foldOwned || !MemberBidi.isOrderNeutral(prop.data) && MemberBidi.override(properties) == null) {
                    return Admission.Refused("member-prop:UnicodeBidi")
                }
            }
            in MemberSideSpace.OWNED_TYPES, in MemberBox.RADIUS_TYPES, "BackdropFilter" -> {
                if (!foldOwned) return Admission.Refused("member-prop:${prop.type}")
            }
            // Everything else is outside the ring — the fold bails with
            // the property named, the wave-44 contract.
            else -> return Admission.Refused("member-prop:${prop.type}")
        }
        // Wave 48 (lane W4): sup/sub's UA `font-size: smaller` (HTML
        // rendering §15.3.4) — one ×1.2 ladder step down (Blink
        // FontSizeFunctions::SmallerFontSize), the ring's existing
        // `smaller` factor — unless the author declared a size (§6.1).
        if (tag in UA_SHIFT_TAGS && !declaredFontSize) sizeEm = 1f / 1.2f
        if (sizePx == null && monoStep != 1f) sizeEm = (sizeEm ?: 1f) * monoStep
        // Wave 58 (L10): a declaration replaces the tag's shift.
        align?.let { shift = MemberVerticalAlign.shift(it, sizePx, sizeEm) }
        // Wave 58 (L11 U7): the picture of one pixel is a colour, over the background colour.
        val picture = if (imageBehind) OnePixelPicture.ink(properties) else null
        if (picture != null) background = bandOver(picture, background)
        fill?.let { ink = it }
        // Wave 60 (css-backgrounds-4): the background is seen in the letters, not as a box. Letters with an ink of
        // their own cover it.
        val inLetters = LetterGradient.fill(properties)
        var letters: LetterGradient? = null
        if (inLetters != null) {
            if (ink?.a == 0f) {
                if (inLetters is LetterGradient.Fill.Gradient) letters = inLetters.letters
                if (inLetters == LetterGradient.Fill.BackgroundColor) background?.let { ink = it }
            }
            background = null
            if (inLetters != LetterGradient.Fill.Other) imageBehind = false
        }
        // A styleless border never paints (css-backgrounds-3 §3.2) — only
        // report the loss when a style keyword makes the box real.
        val stated = buildList {
            if (borderStyleSeen) add("$BORDER_LOSS(${losses.joinToString(",")})")
            // Wave 52 (lane L9): the un-hung punctuation, named per keyword
            // so logcat can tell `first` from `last` (css-text-3 §8.3).
            hangingKeywords?.let { add("hanging-punctuation($it)") }
            if (imageBehind && picture == null) add("background-image")
        }
        return Admission.Admitted(
            Style(ink, sizePx, sizeEm, weight, italic, underline, lineThrough, shift, background, mono, own = own, letters = letters),
            stated,
        )
    }

    /**
     * Wave 48 (lane W4) — compose a ONE-LEVEL nested member's admitted
     * style onto its enclosing member's, for the fold's per-piece span
     * emission (subelements-002's `<i>e = mc<sup>2</sup></i>`): the
     * nested box inherits the outer's inheritable attributes (css-cascade
     * -4 §7.3) unless it declares its own, decorations accumulate over
     * descendants (css-text-decor-3 §2.1 propagation), and a relative
     * nested size resolves against the OUTER box (css-values-4 §6.1.1 —
     * its parent is the outer member, not the paragraph). Returns null
     * for the one shape no flat span can express: BOTH boxes shifted
     * (vertical-align offsets ADD box-by-box; a compound shift needs the
     * tree the fold flattened away — zero corpus presence, named wall).
     */
    fun composeNested(outer: Style, nested: Style): Style? {
        // Compound sup/sub-in-sup/sub cannot be expressed flat — refuse.
        if (outer.shift != null && nested.shift != null) return null
        // The nested member's own declarations win; else the outer's
        // inheritable attributes flow through (ink, weight, slant).
        val sizePx: Float?
        val sizeEm: Float?
        when {
            // Nested absolute size stands on its own.
            nested.fontSizePx != null -> { sizePx = nested.fontSizePx; sizeEm = null }
            // Nested factor resolves against the OUTER size: px parent →
            // absolute; factor/unstyled parent → factors multiply.
            nested.fontSizeEm != null -> {
                if (outer.fontSizePx != null) {
                    sizePx = outer.fontSizePx * nested.fontSizeEm; sizeEm = null
                } else {
                    sizePx = null; sizeEm = (outer.fontSizeEm ?: 1f) * nested.fontSizeEm
                }
            }
            // No nested size — the outer's own (possibly relative) size
            // inherits down unchanged.
            else -> { sizePx = outer.fontSizePx; sizeEm = outer.fontSizeEm }
        }
        // The nested shift's PARENT is the outer member — rewrite the
        // seed's paragraph-relative parent with the outer's size encoding
        // (see VerticalShift's banner for the Blink px rule it feeds).
        // Wave 58 (L10): a length kept as a factor was one of the nested
        // member's PARENT size; restate it in px or paragraph sizes.
        val shift = nested.shift?.let { own ->
            val outerPx = outer.fontSizePx
            val ownEm = own.lengthEm
            own.copy(
                parentPx = outerPx,
                parentEm = outer.fontSizeEm ?: 1f,
                lengthPx = own.lengthPx ?: if (outerPx != null && ownEm != null) ownEm * outerPx else null,
                lengthEm = if (outerPx != null || ownEm == null) null else ownEm * (outer.fontSizeEm ?: 1f),
            )
        } ?: outer.shift
        return Style(
            ink = nested.ink ?: outer.ink,
            fontSizePx = sizePx,
            fontSizeEm = sizeEm,
            fontWeight = nested.fontWeight ?: outer.fontWeight,
            // OR is the §6.1 approximation: a nested `font-style: normal`
            // cannot un-slant an italic outer here — no corpus member
            // declares one, and modeling it needs a tri-state the ring
            // does not carry (stated, not silent).
            italic = outer.italic || nested.italic,
            // §2.1: decorations PROPAGATE — an outer underline paints
            // over nested descendants, and a nested one adds to it.
            underline = outer.underline || nested.underline,
            lineThrough = outer.lineThrough || nested.lineThrough,
            shift = shift,
            // `background-color` does not inherit (css-backgrounds-3 §2.1), but
            // the OUTER inline box spans its nested members, so its band is
            // painted behind theirs (CSS 2.1 Appendix E, step 7.2.1).
            background = bandOver(nested.background, outer.background),
            mono = outer.mono || nested.mono,
            own = nested.own.over(outer.own),
            // The outer box spans its nested members; one with an ink of its own covers it.
            letters = nested.letters ?: if ((nested.ink?.a ?: 0f) > 0f) null else outer.letters,
        )
    }

    /** Wave 57 (L4 U4): the band one range shows where a nested box lies on its
     *  outer box — a flat span has one background, so a translucent nested
     *  colour is composited over the outer one (css-color-4 §11, source-over). */
    private fun bandOver(top: Ink?, below: Ink?): Ink? {
        // One of the two alone, or a nested band that hides the outer one.
        if (top == null) return below
        if (below == null || top.a >= 1f) return top
        // Source-over on un-premultiplied sRGB channels.
        val rest = below.a * (1f - top.a)
        val alpha = top.a + rest
        if (alpha <= 0f) return null
        fun mix(t: Float, b: Float) = (t * top.a + b * rest) / alpha
        return Ink(mix(top.r, below.r), mix(top.g, below.g), mix(top.b, below.b), alpha)
    }

    /**
     * Wave 48 (fix lane F5) — resolve a [VerticalShift] to Blink's PIXEL
     * rule, in ONE place per platform (the Swift twin is
     * InlineSpanRing.swift `shiftPx`, feeding Text.baselineOffset; this
     * one feeds InlineSpanContent's BaselineShift conversion). Extracted
     * because the rule previously lived inline at both seams with ZERO
     * unit coverage — S5's mutation of `/3+1 → /3` passed all 4644 native
     * tests; the pins on this helper (InlineSpanRingTest /
     * InlineSpanRingTests, same rows both sides) close that hole.
     *
     * The arithmetic ([VerticalShift]'s banner has the ref verification):
     *   parent  = parentPx ?? parentEm × paragraph  — the px-or-factor
     *             encoding [admit] seeds (factor 1 for a direct member)
     *             and [composeNested] rewrites for nested members;
     *   super  →  parent/3 + 1   (raise — positive);
     *   sub    → −(parent/5 + 1) (lower — negative);
     * per Blink LayoutBoxModelObject::VerticalPosition's resolution of
     * the `super`/`sub` vertical-align keywords.
     */
    fun shiftPx(shift: VerticalShift, paragraphFontSizePx: Float): Float {
        // The PARENT box's resolved size: absolute when the enclosing
        // member declared px, else its factor against the paragraph.
        // Wave 58 (L10): a declared length is the distance itself (CSS 2.1
        // §10.8.1), px or a factor of the paragraph's size.
        shift.lengthPx?.let { return it }
        shift.lengthEm?.let { return it * paragraphFontSizePx }
        val parentPx = shift.parentPx ?: (shift.parentEm * paragraphFontSizePx)
        // Blink's keyword resolution — the direction carries the sign
        // (positive raises, matching Text.baselineOffset and the positive
        // BaselineShift multiplier convention on Compose).
        return if (shift.up) parentPx / 3f + 1f else -(parentPx / 5f + 1f)
    }

    /** [shiftPx] on the pixel row it is painted on: Chromium snaps a raised or
     *  lowered word to whole rows (wave 57), and so does BaselineShift. */
    fun paintedShiftPx(shift: VerticalShift, paragraphFontSizePx: Float): Int =
        Math.round(shiftPx(shift, paragraphFontSizePx))

    /** FontSize wire → absolute px or a paragraph-relative factor. */
    private sealed interface FontSizeValue {
        data class Px(val px: Float) : FontSizeValue
        data class Factor(val factor: Float) : FontSizeValue
    }

    /** Wave 60: the declared size in [properties]: px, or a factor of the parent's. */
    internal fun fontSize(properties: List<IRProperty>): Pair<Float?, Float?> =
        when (val size = properties.lastOrNull { it.type == "FontSize" }?.let { extractFontSize(it.data) }) {
            is FontSizeValue.Px -> size.px to null
            is FontSizeValue.Factor -> null to size.factor
            null -> null to null
        }

    /**
     * The FontSize wire shapes, mirrored from TextStyleApplier's
     * extractFontSize (the paragraph pipeline's own read) so the span and
     * the paragraph can never disagree about a shape:
     *   {"px":N}/"pixels" → absolute; absolute keywords → the §2.4 ladder;
     *   {"original":{"type":"length","original":{"v":N,"u":"EM"|"REM"}}} →
     *   factor / rem px; percentage → factor; relative smaller/larger →
     *   the ×1.2 ladder step factor. Unknown → null (the caller refuses).
     */
    private fun extractFontSize(data: kotlinx.serialization.json.JsonElement): FontSizeValue? {
        if (data is JsonObject) {
            // Resolved pixels (DynamicValueResolver adds "px" upstream).
            data["px"]?.jsonPrimitive?.floatOrNull?.let { return FontSizeValue.Px(it) }
            data["pixels"]?.jsonPrimitive?.floatOrNull?.let { return FontSizeValue.Px(it) }
            val original = data["original"] as? JsonObject ?: return null
            when (original["type"]?.jsonPrimitive?.contentOrNull) {
                // css-fonts-4 §2.5.1 absolute-size ladder (TextStyleApplier's
                // exact px values, so the two reads agree to the pixel).
                "absolute", "absoluteKeyword" -> {
                    return when (original["keyword"]?.jsonPrimitive?.contentOrNull?.lowercase()) {
                        "xx-small" -> FontSizeValue.Px(9f)
                        "x-small" -> FontSizeValue.Px(10f)
                        "small" -> FontSizeValue.Px(13f)
                        "medium" -> FontSizeValue.Px(16f)
                        "large" -> FontSizeValue.Px(18f)
                        "x-large" -> FontSizeValue.Px(24f)
                        "xx-large" -> FontSizeValue.Px(32f)
                        "xxx-large" -> FontSizeValue.Px(48f)
                        else -> null
                    }
                }
                // §2.5 smaller/larger — one ×1.2 ladder step off the parent.
                "relative" -> {
                    return when (original["keyword"]?.jsonPrimitive?.contentOrNull?.lowercase()) {
                        "larger" -> FontSizeValue.Factor(1.2f)
                        "smaller" -> FontSizeValue.Factor(1f / 1.2f)
                        else -> null
                    }
                }
                // css-values-4 §6.1.1 — em against the parent (= the fold
                // host), rem against the 16px pinned root.
                "length" -> {
                    val inner = original["original"] as? JsonObject
                    val v = inner?.get("v")?.jsonPrimitive?.floatOrNull ?: return null
                    return when (inner["u"]?.jsonPrimitive?.contentOrNull?.uppercase()) {
                        "EM" -> FontSizeValue.Factor(v)
                        "REM" -> FontSizeValue.Px(v * 16f)
                        else -> null
                    }
                }
                // css-fonts-4 §2.5 <percentage> — against the parent size.
                "percentage" -> {
                    val pct = original["value"]?.jsonPrimitive?.floatOrNull ?: return null
                    return FontSizeValue.Factor(pct / 100f)
                }
            }
        }
        return null
    }

    /** Wave 57 (lane L3): the same colour read, for MemberDecorationLines. */
    fun inkOf(data: kotlinx.serialization.json.JsonElement): Ink? = extractInk(data)

    /** The wire's sRGB color shape ({"srgb":{r,g,b[,a]}}) → [Ink]. */
    private fun extractInk(data: kotlinx.serialization.json.JsonElement): Ink? {
        val srgb = (data as? JsonObject)?.get("srgb") as? JsonObject ?: return null
        val r = srgb["r"]?.jsonPrimitive?.floatOrNull ?: return null
        val g = srgb["g"]?.jsonPrimitive?.floatOrNull ?: return null
        val b = srgb["b"]?.jsonPrimitive?.floatOrNull ?: return null
        // Alpha is optional on the wire (opaque when absent).
        val a = srgb["a"]?.jsonPrimitive?.floatOrNull ?: 1f
        return Ink(r, g, b, a)
    }

    /** Component-wise equality with a 1/255 tolerance — the wire ships
     *  0..1 floats quantized from 8-bit channels, so exact-float compare
     *  would refuse colors that rasterize identically. */
    private fun inkEquals(a: Ink, b: Ink): Boolean {
        val eps = 1f / 255f
        return kotlin.math.abs(a.r - b.r) <= eps && kotlin.math.abs(a.g - b.g) <= eps &&
            kotlin.math.abs(a.b - b.b) <= eps && kotlin.math.abs(a.a - b.a) <= eps
    }

    /** A lowercased bare-keyword read (string primitive or the shared
     *  keyword-object shapes), for FontStyle / TextDecorationStyle. */
    private fun extractKeywordish(data: kotlinx.serialization.json.JsonElement): String? =
        ValueExtractors.extractKeyword(data)?.lowercase()

    /** Wave 52 (lane L9) — the HangingPunctuation wire: a JsonArray of
     *  keywords (`["LAST"]`, `["FIRST","ALLOW_END"]`, css-text-3 §8.3) or
     *  one bare keyword (`"none"`), lowercased and comma-joined for the
     *  stated-loss label. Never refuses: the wire is what the converter
     *  emitted for a parse-only property, and an unreadable shape simply
     *  names the loss without keywords (the label is diagnostic only). */
    private fun extractHangingKeywords(data: kotlinx.serialization.json.JsonElement): String =
        when (data) {
            is JsonArray -> data.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.lowercase() }
                .joinToString(",")
            else -> ValueExtractors.extractKeyword(data)?.lowercase() ?: ""
        }

    /** TextDecorationLine wire: a JsonArray of keywords or one bare
     *  keyword — normalized lowercase with the wire's LINE_THROUGH
     *  underscore turned back into the css hyphen (the same
     *  canonicalization TextStyleApplier.extractDecorationLineFlags
     *  applies). Null = unreadable shape (the caller refuses). */
    private fun extractDecorationLines(data: kotlinx.serialization.json.JsonElement): List<String>? =
        when (data) {
            is JsonArray -> data.map {
                (it as? JsonPrimitive)?.contentOrNull?.lowercase()?.replace('_', '-') ?: return null
            }
            else -> ValueExtractors.extractKeyword(data)?.lowercase()?.replace('_', '-')
                ?.let { listOf(it) }
        }

    /**
     * Map a span range from the fold's MERGED string into the leaf
     * pipeline's final render string. Between the two, the pipeline's
     * only character-level rewrites are (both platforms, verified against
     * the actual surgery sites):
     *   • U+00AD soft-hyphen DELETION (SoftHyphenPolicy, `hyphens: none`);
     *   • collapsible-space DELETION or '\n' REPLACEMENT and hard-break
     *     '\n' INSERTION (the greedy pre-break — Compose rule B /
     *     iOS GreedyLineBreaker);
     *   • hyphen-character INSERTION at a taken break (U+2010 / '-').
     * The alignment below walks both strings under exactly that op set —
     * matching characters advance both, a deletable original char
     * (space / soft hyphen) advances the original, an insertable
     * transformed char ('\n' / hyphen) advances the transformed — and
     * returns null the moment the strings cannot be explained by those
     * ops (the caller logs and falls back to an un-spanned render:
     * degraded STYLE, never wrong GLYPHS).
     *
     * Wave 52 (lane L9, F4) adds ONE more surgery, tried only when the
     * op set above cannot explain the string (so every pre-wave-52 answer
     * is byte-identical): the drawn-marker clamp's `kept lines + "…"`
     * (see [clampedAlignment]).
     *
     * @return transformed-string index for each original index 0..len
     *   (inclusive end sentinel), or null when unalignable.
     */
    fun alignment(original: String, transformed: String): IntArray? =
        // The plain op set first — the wave-47 walk, unchanged.
        walk(original, transformed, hideTail = false)
            // Only then the clamp's hidden tail (null when no marker ends it).
            ?: clampedAlignment(original, transformed)

    /**
     * Wave 52 (lane L9, F4) — the drawn-marker CLAMP's surgery. A fired run
     * under a `line-clamp` whose marker is drawn renders
     * `kept lines + "…"` (GreedyLineBreaker.clampLines via PreBreakPipeline):
     * every original character past the kept prefix is HIDDEN —
     * css-overflow-4 §4.2 hides content at the end of the last line, at
     * soft wrap opportunities, to make room for the ellipsis — and the
     * marker is inserted. Without this arm the walk ran off the end of the
     * prefix and answered null, so a styled member ahead of the clamp lost
     * its style (the seam's un-styled fallback). Hidden characters map onto
     * the marker's offset, so a wholly hidden member styles nothing; the
     * end sentinel stops BEFORE the marker, which is styled as the block
     * container's own anonymous inline (css-overflow-4 §4.2), never as a
     * member's. Twin: InlineSpanRing.swift `clampedAlignment`.
     */
    private fun clampedAlignment(original: String, transformed: String): IntArray? {
        // The ONE marker string the clamp bakes (css-overflow-4 §4.2 `auto`).
        val marker = com.styleconverter.runtime.typography.wrapping.GreedyLineBreaker.BLOCK_ELLIPSIS_MARKER
        // No trailing marker → no clamp surgery to explain: stay unalignable.
        if (!transformed.endsWith(marker)) return null
        // Align against the kept prefix; whatever the prefix leaves is hidden.
        return walk(original, transformed.dropLast(marker.length), hideTail = true)
    }

    /** The alignment walk proper — see [alignment]; [hideTail] admits the
     *  clamp's hidden tail once the transformed string is exhausted. */
    private fun walk(original: String, transformed: String, hideTail: Boolean): IntArray? {
        val map = IntArray(original.length + 1)
        var i = 0 // original cursor
        var j = 0 // transformed cursor
        while (i < original.length) {
            val oc = original[i]
            when {
                // Verbatim character — the overwhelming common case.
                j < transformed.length && oc == transformed[j] -> {
                    map[i] = j; i++; j++
                }
                // A collapsible space rewritten as the line break it
                // became (the pre-break's space→'\n' replacement).
                oc == ' ' && j < transformed.length && transformed[j] == '\n' -> {
                    map[i] = j; i++; j++
                }
                // Deleted original char: collapsed space or stripped shy
                // (U+00AD written escaped — the glyph is invisible in code).
                oc == ' ' || oc == '\u00AD' -> {
                    map[i] = j; i++
                }
                // Wave 60, round 9: a forced break that is the end of a paragraph of its own (LastLineAlign.sided).
                oc == '\n' && !hideTail -> {
                    map[i] = j; i++
                }
                // Inserted transformed char: a hard break or the
                // materialized hyphen (UA U+2010, ASCII '-').
                j < transformed.length && (transformed[j] == '\n' ||
                    transformed[j] == '\u2010' || transformed[j] == '-') -> {
                    j++
                }
                // Wave 52 (lane L9, F4): past the clamp's kept prefix every
                // original char is hidden — it maps onto the marker's offset.
                hideTail && j >= transformed.length -> {
                    map[i] = j; i++
                }
                // Anything else is surgery this map does not model.
                else -> return null
            }
        }
        map[original.length] = transformed.length
        return map
    }
}
