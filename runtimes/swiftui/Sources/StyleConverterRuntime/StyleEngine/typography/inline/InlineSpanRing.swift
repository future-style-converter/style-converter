//
//  InlineSpanRing.swift
//  StyleEngine/typography/inline — Wave 47 (lane Z6): the STYLED-SPAN
//  RING, the third breach in the inline-run wall, iOS half.
//
//  Waves 44/45 fold text-and-plain-span hosts into one paragraph but
//  bail the moment a member carries live styling — the folded string is
//  one uniform style. Measured victims (wave46-final, browser-ref SSIM):
//  css-overflow/block-ellipsis-004/005/006 (the bold-italic-1.5em
//  bordered <span> member renders as a full-width block — ios-ref
//  0.8997/0.9093/0.9093) and css-text-decor/text-decoration-inset-014
//  (an underlined <u> member stacks on its own line — ios-ref 0.9317).
//
//  THE RING. An inline box's own `color` / `font-*` / `text-decoration-*`
//  apply to exactly its glyphs inside the shared inline formatting
//  context (CSS 2.1 §9.4.2; css-text-decor-3 §2.1). SwiftUI expresses
//  that natively as CONCATENATED per-segment Texts — `Text(a) +
//  Text(b).underline() + Text(c)` flows as ONE paragraph with per-range
//  attributes — so the fold records each styled member's RANGE over the
//  merged string plus this ring's typed Style, and PlaceholderLabel
//  splits its final display string at the (alignment-remapped)
//  boundaries and builds the concatenation. Chosen over an
//  AttributedString rebuild because the label's whole modifier chain
//  (font / kerning / line limit / pinned line boxes) already hangs off a
//  `Text`, and Text concatenation keeps every downstream stage untouched.
//
//  ADMISSION — byte-parallel with the Compose twin
//  (runtimes/compose/.../typography/inline/InlineSpanRing.kt), including
//  the walls:
//    • Color / FontSize (px, em/% factor, keyword ladder) / FontWeight /
//      FontStyle ride.
//    • TextDecorationLine / Color / Style / Thickness and
//      TextUnderlineOffset ride since wave 57 (lane L3): the paragraph
//      paints each member's line itself, in its own colour and place
//      (MemberDecorationLines). Before, the segment's own underline drew it.
//    • BoxDecorationBreak inert.
//    • Border longhands: a STATED LOSS (the fold's paragraph geometry
//      beats the stacked full-width block by the measured margins above;
//      the dropped box ink is reported for the seam's log, never silent).
//  Everything else refuses with the property named (`member-prop:` in
//  the fold's logged bail).
//
//  Pure Foundation so XCTest pins admission + alignment on the verbatim
//  wave46-final wire payloads without a render surface.
//

import Foundation

enum InlineSpanRing {

    /// Normalized sRGB 0..1 — the IR's own color space, kept SwiftUI-free
    /// so the fold stays pure (the label builds the Color).
    struct Ink: Equatable {
        let r: Double
        let g: Double
        let b: Double
        let a: Double
    }

    /// Wave 48 (lane W4) — a `sup`/`sub` member's UA baseline shift
    /// (HTML rendering §15.3.4: `sup { vertical-align: super }`,
    /// `sub { vertical-align: sub }`). Blink resolves the two keywords in
    /// LayoutBoxModelObject::VerticalPosition as PIXELS off the PARENT's
    /// computed font-size — super raises by size/3 + 1, sub lowers by
    /// size/5 + 1 — verified against the frozen subelements-002 ref
    /// (parent 32px → predicted raise 11.67px, measured ≈12px; the
    /// member's OWN size would predict 9.9px, clearly off). The parent's
    /// size travels in the same px-or-paragraph-factor encoding the
    /// font-size fields use, so the label resolves it exactly.
    struct VerticalShift: Equatable {
        /// true = super (raise), false = sub (lower).
        var up: Bool
        /// The PARENT box's absolute size in px, when the enclosing
        /// member declared one — else nil.
        var parentPx: CGFloat? = nil
        /// Else the parent's size as a factor of the paragraph's resolved
        /// size (1.0 for a direct member — its parent IS the paragraph).
        var parentEm: CGFloat = 1
        /// Wave 58 (L10): a declared `vertical-align` LENGTH in px (positive
        /// raises), or nil. Replaces the keyword rule in `shiftPx`.
        var lengthPx: CGFloat? = nil
        /// Else the declared length as a factor of the paragraph's size.
        var lengthEm: CGFloat? = nil
    }

    /// One member's admitted span attribution. All-nil/false = plain: the
    /// member folds exactly like a wave-44 policy-only span and no span
    /// is recorded for it.
    struct Style: Equatable {
        /// The member's own `color`, or nil = inherit the paragraph's.
        var ink: Ink? = nil
        /// Absolute font-size in px (px / keyword ladder wires).
        var fontSizePx: CGFloat? = nil
        /// Relative font-size FACTOR (em / % / smaller / larger wires) —
        /// multiplied against the paragraph's resolved size in the label
        /// (the fold host is the CSS parent, css-values-4 §6.1.1).
        var fontSizeEm: CGFloat? = nil
        /// Numeric weight 100..900 (the wire is pre-normalized).
        var fontWeight: Int? = nil
        /// css-fonts-4 §2.2 italic/oblique slant.
        var italic: Bool = false
        /// Underline: `text-decoration-line: underline` or the UA `<u>`
        /// rule (HTML rendering §15.3.3) — the one UA ink this ring
        /// models, which is why `u` joins the styled tag ring.
        var underline: Bool = false
        /// `text-decoration-line: line-through`.
        var lineThrough: Bool = false
        /// Wave 48 (lane W4): the `sup`/`sub` UA baseline shift, or nil
        /// for every horizontal member — the pre-wave-48 shapes all carry
        /// nil, so `isPlain` comparisons are untouched by construction.
        var shift: VerticalShift? = nil
        /// Wave 52 (lane L9, the HANGING-WHITESPACE ring ported from
        /// Compose wave 50 / lane B9): the member's own `background-color`,
        /// first admitted for a GLYPH-LESS member, since waves 56 / 57 for
        /// every member (see `admit`) — a solid
        /// band behind its advance width (css-backgrounds-3 §2.1), which
        /// AttributedString.backgroundColor expresses per-range. nil for
        /// every pre-wave-52 shape, so `isPlain` is untouched by
        /// construction. Twin: InlineSpanRing.kt `Style.background`.
        var background: Ink? = nil
        /// Wave 58 (L10): the width of the member's side margin, border and
        /// padding, before and after its glyphs (MemberSideSpace). The label
        /// writes them as pieces of the line.
        var leadPx: CGFloat = 0
        var trailPx: CGFloat = 0
        /// Wave 59 (lane L3): the member is drawn in the monospaced face
        /// (a `<code>`: PhraseMember).
        var mono = false
        /// Wave 59: an empty inline-block that stands here on the baseline
        /// (LineStrut); it paints nothing and makes the line taller.
        var strut: LineStrut.Size? = nil
        /// Wave 60: a box that stands on the line (LineAtom).
        var atom: LineAtom.Box? = nil
        /// Wave 60: letter spacing, small capitals, family and line-height of
        /// the member's own (MemberTextStyle).
        var own = MemberTextStyle.Values()
        /// Wave 60: the gradient seen in the member's letters (`background-clip: text`).
        var letters: LetterGradient? = nil

        /// True when no attribute differs from plain inherited text.
        var isPlain: Bool { self == Style() }
    }

    /// The admission verdict for one glyph-bearing member.
    enum Admission {
        /// The member folds; `statedLossTypes` names any box ink the ring
        /// consciously drops (border longhands) for the seam's log.
        case admitted(Style, statedLossTypes: [String])
        /// Outside the ring — the fold bails with this reason verbatim.
        case refused(String)
    }

    /// Name of the stated loss of a border no `MemberBox` paints.
    static let borderLoss = "border-box-ink"

    /// Wave 48 (lane W4) — the UA-ITALIC family (HTML rendering §15.3.4:
    /// `cite, dfn, em, i, var { font-style: italic }`). Their one UA rule
    /// is a slant the span expresses exactly, so the whole family joins
    /// the ring together — admitting only the corpus-present `i` would be
    /// a carve-out, and the rule covers all five identically.
    static let uaItalicTags: Set<String> = ["i", "em", "cite", "var", "dfn"]

    /// Wave 48 (lane W4) — the UA-shifted pair (HTML rendering §15.3.4:
    /// `sub, sup { font-size: smaller }` plus the vertical-align
    /// super/sub keywords `VerticalShift`'s banner derives).
    static let uaShiftTags: Set<String> = ["sup", "sub"]

    /// The glyph-member tags this ring styles: the wave-44 no-UA-ink
    /// trio, `u` (wave 47 — UA underline), and the wave-48 UA-italic +
    /// UA-shifted families whose UA rules the ring now models per-range.
    /// Wave 57 (L4 U4): `a` — nothing to seed, because a link's UA colour
    /// and underline depend on `href` and `:visited`, which only the
    /// producer sees; it writes them on the wire as ordinary declarations.
    static let styledMemberTags: Set<String> =
        Set(["span", "time", "data", "u", "a"]).union(uaItalicTags).union(uaShiftTags)
            .union(PhraseMember.tags)

    /// The border-box longhands a styled member may carry as a STATED
    /// loss (banner). Colors are paint-inert without a style
    /// (css-backgrounds-3 §3.2) and join the loss when a style makes the
    /// box real.
    private static let borderLossTypes: Set<String> = [
        "BorderTopStyle", "BorderRightStyle", "BorderBottomStyle", "BorderLeftStyle",
        "BorderTopWidth", "BorderRightWidth", "BorderBottomWidth", "BorderLeftWidth",
    ]
    private static let borderColorTypes: Set<String> = [
        "BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor",
    ]

    /// Admit one glyph-bearing member's property bag, or refuse with the
    /// first offending property named. `Hyphens` is skipped — the fold's
    /// adoption walk owns it (css-text-3 §5.3). Byte-parallel with
    /// InlineSpanRing.kt's admit.
    ///
    /// - Parameter glyphless: wave 52 (lane L9) — true when the member's
    ///   text is white space and nothing else (the fold computes it, twin
    ///   of InlineRunFold.kt's predicate). Only then may `white-space`
    ///   (preserving keywords) ride — see its arm below. Defaults false so every pre-wave-52 caller and pin
    ///   answers byte-identically.
    static func admit(tag: String,
                      properties: [IRProperty],
                      hostProperties: [IRProperty],
                      glyphless: Bool = false,
                      // Wave 58 (L10): true when the caller is the fold's own
                      // member arm, which answers for side space
                      // (MemberSideSpace) and `unicode-bidi` (MemberBidi)
                      // itself. Nested members keep the refusal.
                      foldOwned: Bool = false) -> Admission {
        // The UA <u> underline (HTML rendering §15.3.3) seeds the style;
        // wave 48 (lane W4) seeds the UA-italic slant and the sup/sub
        // shift the same way (§15.3.4 — a DIRECT member's shift parent is
        // the paragraph, factor 1; composeNested rewrites nested parents).
        var style = Style(
            italic: uaItalicTags.contains(tag),
            underline: tag == "u",
            shift: tag == "sup" ? VerticalShift(up: true)
                 : tag == "sub" ? VerticalShift(up: false) : nil
        )
        // Whether the member DECLARED font-size — an author declaration
        // beats the sup/sub UA `font-size: smaller` seed (cascade origin
        // order, css-cascade-4 §6.1: author over user agent).
        var declaredFontSize = false
        // Wave 58 (L10): the member's declared `vertical-align`, if any.
        var align: MemberVerticalAlign.Value? = nil
        // Border longhands seen — one stated loss when a style keyword
        // makes any side real (§3.2 initial `none` paints nothing).
        var borderStyleSeen = false
        var losses: [String] = []
        // Wave 52 (lane L9) — the member's `hanging-punctuation` keywords,
        // kept only to NAME the stated loss below (nil = not declared).
        var hangingKeywords: String? = nil
        // Wave 60: `-webkit-text-fill-color`, in place of `color` for the letters.
        var fill: CSSTokenParser.RGBA? = nil
        // Wave 57 (L1) — the member paints an image behind its glyphs.
        var imageBehind = false
        // Wave 56 (L15 U2): a declaration that only restates the initial value
        // (static, 0px, `none`, transparent — the post-load extractor pins
        // them on every element) paints and moves nothing: InertInitialValue.
        // Wave 57 (L15 U6): a browser spelling / grammar marker is a line
        // of its own, and owns the decoration colour beside it (ErrorMarkerLine).
        let errorMarker = ErrorMarkerLine.of(properties)
        for prop in properties where !InertInitialValue.holds(prop) {
            if errorMarker != nil, ErrorMarkerLine.owns(prop) { continue }
            // Wave 60: what the line has anyway, what an inline box does not take,
            // and the text properties a span can carry.
            switch MemberTextStyle.answer(prop, among: properties, tag: tag, host: hostProperties, into: &style.own) {
            case .inert, .read: continue
            case .refused(let reason): return .refused(reason)
            case nil: break
            }
            switch prop.type {
            // Wave 59: `font-family` of a phrase tag (PhraseMember).
            case "FontFamily":
                guard PhraseMember.isMono(tag), PhraseMember.namesMono(prop) else {
                    return .refused("member-prop:FontFamily")
                }
                style.mono = true
            // Paragraph policy — the fold's adoption walk owns it.
            case "Hyphens":
                continue
            // The member's own text ink (css-color-4 §3.2).
            case "Color":
                guard let ink = extractInk(prop.data) else {
                    return .refused("member-prop:Color-unresolved")
                }
                style.ink = ink
            // css-fonts-4 §2.5 — absolute px or a parent-relative factor.
            case "FontSize":
                switch extractFontSize(prop.data) {
                case .px(let px): style.fontSizePx = px; declaredFontSize = true
                case .factor(let f): style.fontSizeEm = f; declaredFontSize = true
                case nil: return .refused("member-prop:FontSize-unresolved")
                }
            // css-fonts-4 §2.2 — the wire is pre-normalized 100..900.
            case "FontWeight":
                // Two wire shapes: `bold` is `{"weight":700,…}`, a number in the
                // source (`700`, and every computed style) is the bare number.
                var number: IRValue? = prop.data
                if case .object(let o) = prop.data { number = o["weight"] }
                guard let w = number?.intValue else {
                    return .refused("member-prop:FontWeight-unresolved")
                }
                style.fontWeight = w
            // css-fonts-4 §2.2 font-style — italic/oblique slant; a
            // declared `normal` RESETS the wave-48 UA-italic seed (author
            // over user agent, css-cascade-4 §6.1).
            case "FontStyle":
                switch ValueExtractors.extractKeyword(prop.data)?.lowercased() {
                case "italic", "oblique": style.italic = true
                case "normal": style.italic = false
                default: return .refused("member-prop:FontStyle-unresolved")
                }
            // css-text-decor-3 §2.1 — underline/line-through only;
            // per-range overline exists on neither platform.
            case "TextDecorationLine":
                guard let lines = extractDecorationLines(prop.data) else {
                    return .refused("member-prop:TextDecorationLine-unresolved")
                }
                for line in lines {
                    switch line {
                    case "underline": style.underline = true
                    case "line-through": style.lineThrough = true
                    // Painted by the paragraph like the two above.
                    case "none", "overline": break
                    default: return .refused("member-prop:TextDecorationLine:\(line)")
                    }
                }
            // §2.2 — any colour rides: the paragraph's own overlay draws the
            // member's line (wave 57, lane L3 — MemberDecorationLines).
            case "TextDecorationColor":
                guard extractInk(prop.data) != nil else {
                    return .refused("member-prop:TextDecorationColor-unresolved")
                }
            // Read by the same painter (css-text-decor-4 §2.3 to §2.5).
            case "TextDecorationStyle", "TextDecorationThickness", "TextUnderlineOffset": break
            // ── Wave 52 (lane L9) — the HANGING-WHITESPACE ring (twin of
            // InlineSpanRing.kt wave 50 / lane B9) ─────────────────────────
            // `white-space` is a PARAGRAPH policy: the label lays the merged
            // string out under ONE mode, so a member cannot carry its own.
            // The single exception is a member with NO GLYPHS — its text is
            // white space and nothing else, so the keyword governs only how
            // that white space is processed, and the fold honours it exactly
            // by appending the run verbatim (css-text-3 §3: `pre`,
            // `pre-wrap` and `break-spaces` PRESERVE spaces). `normal`,
            // `nowrap` and `pre-line` COLLAPSE the run to one space
            // (§4.1.1 — `pre-line` is `white-space-collapse: preserve-
            // breaks`, which keeps segment breaks only; skeptic S3) —
            // appending it verbatim would paint 8 spaces where CSS paints
            // 1, so those refuse rather than lie. Measured victim:
            // css-overflow/line-clamp/block-ellipsis-032's `<span
            // class=hangs>` (8 × U+0020, `white-space: pre-wrap` +
            // `background-color: red`), whose refusal here bailed the whole
            // host to the stacked path — ios P 0.9577 on a WRONG render
            // (`This text is` alone in each 1-line box; the ref paints
            // `This text is left-aligned…`), while Android folds it since
            // wave 50.
            case "WhiteSpace":
                guard glyphless else { return .refused("member-prop:WhiteSpace") }
                switch ValueExtractors.extractKeyword(prop.data)?.lowercased()
                    .replacingOccurrences(of: "_", with: "-") {
                case "pre", "pre-wrap", "break-spaces": break
                default: return .refused("member-prop:WhiteSpace-collapsing")
                }
            // A GLYPH-LESS member's `background-color` (css-backgrounds-3
            // §2.1) is a solid band over its advance width — the painting
            // area of an inline box is its content area (§2.11) —
            // expressible per-range as AttributedString.backgroundColor,
            // which is why it rides here while the ATOM ring still refuses
            // it (an atom has zero advance, so its band would paint
            // nothing).
            // Wave 56 (lane L19) — a glyph-bearing member rides the same
            // way: `<span style="background: black">a</span>bc` is one line
            // with a box behind the "a" (the block-caret tests of css-ui),
            // and refusing it stacked "a" and "bc" as two full-width blocks.
            // Wave 57 (L4 U4) — also with nested members, or as one:
            // `composeNested` keeps the outer band behind the inner glyphs
            // (css-cascade/scope-visited, a painted link around a span).
            case "BackgroundColor":
                guard let band = extractInk(prop.data) else {
                    return .refused("member-prop:BackgroundColor-unresolved")
                }
                style.background = band
            // ── Wave 52 (lane L9) — `hanging-punctuation` is INERT ───────
            // css-text-3 §8.3: the property governs whether a punctuation
            // glyph at the START/END of a LINE hangs outside the line box —
            // a line-end behaviour of the member's own glyphs, not a paint
            // or a paragraph policy. Neither native implements it (parse-
            // only: UnsupportedRubyEmphasisExtractor here, TypographyExtractor's
            // long-tail list on Compose), so the STACKED block the wave-44
            // refusal produced — the member on its own line, in the default
            // ink — is less faithful than a folded line that merely does not
            // hang: the folded `」` keeps its inherited ink and obeys UAX #14
            // LB13 (no break before a closing bracket), exactly as web —
            // which does not hang either — paints it (`字字字` / `字」`,
            // css-text/hanging-punctuation/hanging-punctuation-inline-001
            // web P 0.9849). HONEST SCORE NOTE: the ref HANGS the bracket
            // (one line), and the lane's PNG replay predicts the folded
            // shape scores LOWER than the stacked one on both natives (ios
            // 0.9756 → ≈0.969 P, android 0.9495 → ≈0.945 f — tools/titan/
            // results/wave52-inline-run-wall/replay.json): a correctness
            // change, not a flip, gated by the device A/B. The keyword list
            // is kept so the un-hung punctuation is a STATED loss in the
            // seam's breadcrumb, never a silent drop.
            case "HangingPunctuation":
                hangingKeywords = extractHangingKeywords(prop.data)
            // css-break-4 §5 — fragments a box paint this ring does not
            // paint; inert alongside the border stated-loss below.
            case "BoxDecorationBreak":
                continue
            // Wave 57 (L1): an image behind a few characters is no span
            // attribute. The line keeps its glyphs and ink and the image is a
            // STATED loss, like the border: the refusal broke the line in two
            // (css-pseudo/first-letter-background-image).
            case "BackgroundImage":
                imageBehind = true
            // Wave 60: read after the loop, with the background it clips.
            case "BackgroundClip" where LetterGradient.isText(prop): continue
            case "Generic" where GlyphInk.of([prop], fontSizePx: 16)?.fill != nil:
                fill = GlyphInk.of([prop], fontSizePx: 16)?.fill
            // Wave 58 (L10): a declared `vertical-align`; resolved after the
            // loop, once the member's own size is known.
            case "VerticalAlign":
                guard let value = MemberVerticalAlign.of(prop.data) else {
                    return .refused("member-prop:VerticalAlign")
                }
                align = value
            // Wave 58 (L10): the fold's member arm answers for this itself.
            case "UnicodeBidi":
                guard foldOwned, MemberBidi.isOrderNeutral(prop.data) || MemberBidi.override(properties) != nil else {
                    return .refused("member-prop:UnicodeBidi")
                }
            default:
                // The border box — a stated loss, not a refusal (banner).
                if borderLossTypes.contains(prop.type) {
                    if prop.type.hasSuffix("Style") { borderStyleSeen = true }
                    if !losses.contains(prop.type) { losses.append(prop.type) }
                    continue
                }
                // Paint-inert alone; folded into the loss when styled.
                if borderColorTypes.contains(prop.type) { continue }
                // Wave 58 (L10): side space, read by the fold's member arm.
                if foldOwned, MemberSideSpace.ownedTypes.contains(prop.type)
                    || MemberBox.radiusTypes.contains(prop.type) || prop.type == "BackdropFilter" { continue }
                // Everything else is outside the ring — named refusal.
                return .refused("member-prop:\(prop.type)")
            }
        }
        // Wave 48 (lane W4): sup/sub's UA `font-size: smaller` (HTML
        // rendering §15.3.4) — one ×1.2 ladder step down (Blink
        // FontSizeFunctions::SmallerFontSize), the ring's existing
        // `smaller` factor — unless the author declared a size (§6.1).
        if uaShiftTags.contains(tag), !declaredFontSize { style.fontSizeEm = 1.0 / 1.2 }
        if PhraseMember.isMono(tag), style.fontSizePx == nil {
            let family = properties.last { $0.type == "FontFamily" }
            let step = PhraseMember.sizeFactor(family: family, host: hostProperties)
            if step != 1 { style.fontSizeEm = (style.fontSizeEm ?? 1) * step }
        }
        // Wave 58 (L10): a declaration replaces the tag's shift.
        if let align {
            style.shift = MemberVerticalAlign.shift(align, sizePx: style.fontSizePx, sizeEm: style.fontSizeEm)
        }
        // Wave 58 (L11 U7): the picture of one pixel is a colour, over the background colour.
        let picture = imageBehind ? OnePixelPicture.ink(properties) : nil
        if let picture { style.background = bandOver(picture, style.background) }
        if let fill { style.ink = Ink(r: fill.r, g: fill.g, b: fill.b, a: fill.a) }
        // Wave 60: css-backgrounds-4 §2.2, the background is seen in the letters, not as a box. Letters with an ink
        // of their own cover it.
        let inLetters = LetterGradient.fill(properties)
        if let inLetters {
            if style.ink?.a == 0 {
                if case .gradient(let letters) = inLetters { style.letters = letters }
                if inLetters == .color, let seen = style.background { style.ink = seen }
            }
            style.background = nil
            if inLetters != .other { imageBehind = false }
        }
        // A styleless border never paints — only report a REAL box.
        var stated: [String] = borderStyleSeen ? ["\(borderLoss)(\(losses.joined(separator: ",")))"] : []
        // Wave 52 (lane L9): the un-hung punctuation, named per keyword so
        // the breadcrumb can tell `first` from `last` (css-text-3 §8.3).
        if let hangingKeywords { stated.append("hanging-punctuation(\(hangingKeywords))") }
        if imageBehind, picture == nil { stated.append("background-image") }
        return .admitted(style, statedLossTypes: stated)
    }

    /// Wave 48 (lane W4) — compose a ONE-LEVEL nested member's admitted
    /// style onto its enclosing member's, for the fold's per-piece span
    /// emission (subelements-002's `<i>e = mc<sup>2</sup></i>`): the
    /// nested box inherits the outer's inheritable attributes
    /// (css-cascade-4 §7.3) unless it declares its own, decorations
    /// accumulate over descendants (css-text-decor-3 §2.1 propagation),
    /// and a relative nested size resolves against the OUTER box
    /// (css-values-4 §6.1.1 — its parent is the outer member, not the
    /// paragraph). Returns nil for the one shape no flat span can
    /// express: BOTH boxes shifted (vertical-align offsets ADD box-by-
    /// box; a compound shift needs the tree the fold flattened away —
    /// zero corpus presence, named wall). Twin: InlineSpanRing.kt.
    static func composeNested(outer: Style, nested: Style) -> Style? {
        // Compound sup/sub-in-sup/sub cannot be expressed flat — refuse.
        if outer.shift != nil, nested.shift != nil { return nil }
        // The nested member's own declarations win; else the outer's
        // inheritable attributes flow through (ink, weight, slant).
        var composed = Style()
        if let px = nested.fontSizePx {
            // Nested absolute size stands on its own.
            composed.fontSizePx = px
        } else if let em = nested.fontSizeEm {
            // Nested factor resolves against the OUTER size: px parent →
            // absolute; factor/unstyled parent → factors multiply.
            if let outerPx = outer.fontSizePx {
                composed.fontSizePx = outerPx * em
            } else {
                composed.fontSizeEm = (outer.fontSizeEm ?? 1) * em
            }
        } else {
            // No nested size — the outer's own (possibly relative) size
            // inherits down unchanged.
            composed.fontSizePx = outer.fontSizePx
            composed.fontSizeEm = outer.fontSizeEm
        }
        // The nested shift's PARENT is the outer member — rewrite the
        // seed's paragraph-relative parent with the outer's size encoding
        // (see VerticalShift's banner for the Blink px rule it feeds).
        if var shift = nested.shift {
            shift.parentPx = outer.fontSizePx
            shift.parentEm = outer.fontSizeEm ?? 1
            // Wave 58 (L10): a length kept as a factor was one of the nested
            // member's PARENT size; restate it in px or paragraph sizes.
            if let ownEm = shift.lengthEm {
                if let outerPx = outer.fontSizePx {
                    shift.lengthPx = ownEm * outerPx
                    shift.lengthEm = nil
                } else {
                    shift.lengthEm = ownEm * (outer.fontSizeEm ?? 1)
                }
            }
            composed.shift = shift
        } else {
            composed.shift = outer.shift
        }
        composed.ink = nested.ink ?? outer.ink
        // The outer box spans its nested members; one with an ink of its own covers it.
        composed.letters = nested.letters ?? (nested.ink.map { $0.a > 0 } == true ? nil : outer.letters)
        composed.fontWeight = nested.fontWeight ?? outer.fontWeight
        composed.mono = outer.mono || nested.mono
        composed.own = nested.own.over(outer.own)
        // OR is the §6.1 approximation: a nested `font-style: normal`
        // cannot un-slant an italic outer here — no corpus member
        // declares one, and modeling it needs a tri-state the ring does
        // not carry (stated, not silent).
        composed.italic = outer.italic || nested.italic
        // §2.1: decorations PROPAGATE — an outer underline paints over
        // nested descendants, and a nested one adds to it.
        composed.underline = outer.underline || nested.underline
        composed.lineThrough = outer.lineThrough || nested.lineThrough
        // `background-color` does not inherit (css-backgrounds-3 §2.1), but
        // the OUTER inline box spans its nested members, so its band is
        // painted behind theirs (CSS 2.1 Appendix E, step 7.2.1).
        composed.background = bandOver(nested.background, outer.background)
        return composed
    }

    /// Wave 57 (L4 U4): the band one range shows where a nested box lies on
    /// its outer box — a flat span has one background, so a translucent nested
    /// colour is composited over the outer one (css-color-4 §11, source-over).
    private static func bandOver(_ top: Ink?, _ below: Ink?) -> Ink? {
        // One of the two alone, or a nested band that hides the outer one.
        guard let top else { return below }
        guard let below, top.a < 1 else { return top }
        // Source-over on un-premultiplied sRGB channels.
        let rest = below.a * (1 - top.a)
        let alpha = top.a + rest
        guard alpha > 0 else { return nil }
        let r = (top.r * top.a + below.r * rest) / alpha
        let g = (top.g * top.a + below.g * rest) / alpha
        let b = (top.b * top.a + below.b * rest) / alpha
        return Ink(r: r, g: g, b: b, a: alpha)
    }

    /// Wave 48 (fix lane F5) — resolve a `VerticalShift` to Blink's PIXEL
    /// rule, in ONE place per platform (the Compose twin is
    /// InlineSpanRing.kt `shiftPx`, feeding the BaselineShift multiplier;
    /// this one feeds PlaceholderLabel's Text.baselineOffset, which takes
    /// points directly — positive raises). Extracted because the rule
    /// previously lived inline at both seams with ZERO unit coverage —
    /// S5's mutation of `/3+1 → /3` passed all 4644 native tests; the
    /// pins on this helper (InlineSpanRingTests / InlineSpanRingTest,
    /// same rows both sides) close that hole.
    ///
    /// The arithmetic (`VerticalShift`'s banner has the ref verification):
    ///   parent  = parentPx ?? parentEm × paragraph  — the px-or-factor
    ///             encoding `admit` seeds (factor 1 for a direct member)
    ///             and `composeNested` rewrites for nested members;
    ///   super  →  parent/3 + 1   (raise — positive);
    ///   sub    → −(parent/5 + 1) (lower — negative);
    /// per Blink LayoutBoxModelObject::VerticalPosition's resolution of
    /// the `super`/`sub` vertical-align keywords.
    static func shiftPx(_ shift: VerticalShift, paragraphFontSizePx: CGFloat) -> CGFloat {
        // The PARENT box's resolved size: absolute when the enclosing
        // member declared px, else its factor against the paragraph.
        // Wave 58 (L10): a declared length is the distance itself (CSS 2.1
        // §10.8.1), px or a factor of the paragraph's size.
        if let px = shift.lengthPx { return px }
        if let em = shift.lengthEm { return em * paragraphFontSizePx }
        let parentPx = shift.parentPx ?? shift.parentEm * paragraphFontSizePx
        // Blink's keyword resolution — the direction carries the sign
        // (positive raises, Text.baselineOffset's own convention).
        return shift.up ? parentPx / 3 + 1 : -(parentPx / 5 + 1)
    }

    /// The declared size in `properties`: px, or a factor of the parent's.
    static func fontSize(_ properties: [IRProperty]) -> (px: CGFloat?, em: CGFloat?) {
        switch properties.last(where: { $0.type == "FontSize" }).flatMap({ extractFontSize($0.data) }) {
        case .px(let px): return (px, nil)
        case .factor(let em): return (nil, em)
        case nil: return (nil, nil)
        }
    }

    /// FontSize wire → absolute px or a parent-relative factor.
    private enum FontSizeValue {
        case px(CGFloat)
        case factor(CGFloat)
    }

    /// The FontSize wire shapes, byte-parallel with the Compose twin's
    /// table (which mirrors TextStyleApplier's paragraph read, so span
    /// and paragraph resolution can never disagree about a shape).
    private static func extractFontSize(_ data: IRValue) -> FontSizeValue? {
        guard case .object(let o) = data else { return nil }
        // Resolved pixels (DynamicValueResolver adds "px" upstream).
        if let px = o["px"]?.doubleValue { return .px(CGFloat(px)) }
        if let px = o["pixels"]?.doubleValue { return .px(CGFloat(px)) }
        guard case .object(let original)? = o["original"] else { return nil }
        switch original["type"]?.stringValue {
        // css-fonts-4 §2.5.1 absolute-size ladder (the shared px table).
        case "absolute", "absoluteKeyword":
            switch original["keyword"]?.stringValue?.lowercased() {
            case "xx-small": return .px(9)
            case "x-small": return .px(10)
            case "small": return .px(13)
            case "medium": return .px(16)
            case "large": return .px(18)
            case "x-large": return .px(24)
            case "xx-large": return .px(32)
            case "xxx-large": return .px(48)
            default: return nil
            }
        // §2.5 smaller/larger — one ×1.2 ladder step off the parent.
        case "relative":
            switch original["keyword"]?.stringValue?.lowercased() {
            case "larger": return .factor(1.2)
            case "smaller": return .factor(1.0 / 1.2)
            default: return nil
            }
        // css-values-4 §6.1.1 — em against the parent (= the fold host),
        // rem against the 16px pinned root.
        case "length":
            guard case .object(let inner)? = original["original"],
                  let v = inner["v"]?.doubleValue else { return nil }
            switch inner["u"]?.stringValue?.uppercased() {
            case "EM": return .factor(CGFloat(v))
            case "REM": return .px(CGFloat(v) * 16)
            default: return nil
            }
        // css-fonts-4 §2.5 <percentage> — against the parent size.
        case "percentage":
            guard let pct = original["value"]?.doubleValue else { return nil }
            return .factor(CGFloat(pct) / 100)
        default:
            return nil
        }
    }

    /// Wave 57 (lane L3): the same colour read, for MemberDecorationLines.
    static func ink(of data: IRValue) -> Ink? { extractInk(data) }

    /// The wire's sRGB color shape ({"srgb":{r,g,b[,a]}}) → Ink.
    private static func extractInk(_ data: IRValue) -> Ink? {
        guard case .object(let o) = data,
              case .object(let srgb)? = o["srgb"],
              let r = srgb["r"]?.doubleValue,
              let g = srgb["g"]?.doubleValue,
              let b = srgb["b"]?.doubleValue else { return nil }
        // Alpha is optional on the wire (opaque when absent).
        return Ink(r: r, g: g, b: b, a: srgb["a"]?.doubleValue ?? 1)
    }

    /// Component-wise equality with a 1/255 tolerance — the wire ships
    /// 0..1 floats quantized from 8-bit channels.
    private static func inkEquals(_ a: Ink, _ b: Ink) -> Bool {
        let eps = 1.0 / 255.0
        return abs(a.r - b.r) <= eps && abs(a.g - b.g) <= eps
            && abs(a.b - b.b) <= eps && abs(a.a - b.a) <= eps
    }

    /// TextDecorationLine wire: an array of keywords or one bare keyword,
    /// normalized lowercase with the wire's LINE_THROUGH underscore
    /// turned back into the css hyphen. nil = unreadable (refuse).
    private static func extractDecorationLines(_ data: IRValue) -> [String]? {
        func canon(_ s: String) -> String {
            s.lowercased().replacingOccurrences(of: "_", with: "-")
        }
        if case .array(let items) = data {
            var out: [String] = []
            for item in items {
                guard case .string(let s) = item else { return nil }
                out.append(canon(s))
            }
            return out
        }
        return ValueExtractors.extractKeyword(data).map { [canon($0)] }
    }

    /// Wave 52 (lane L9) — the HangingPunctuation wire: an array of
    /// keywords (`["LAST"]`, `["FIRST","ALLOW_END"]`, css-text-3 §8.3) or
    /// one bare keyword (`"none"`), lowercased and comma-joined for the
    /// stated-loss label. Never refuses: the wire is what the converter
    /// emitted for a parse-only property, and an unreadable shape simply
    /// names the loss without keywords (the label is diagnostic only).
    /// Twin: InlineSpanRing.kt `extractHangingKeywords`.
    private static func extractHangingKeywords(_ data: IRValue) -> String {
        if case .array(let items) = data {
            return items.compactMap { item -> String? in
                guard case .string(let s) = item else { return nil }
                return s.lowercased()
            }.joined(separator: ",")
        }
        return ValueExtractors.extractKeyword(data)?.lowercased() ?? ""
    }

    /// Map span offsets from the fold's MERGED string into the label's
    /// final display string. Between the two, the label's only
    /// character-level rewrites are (verified against the actual surgery
    /// sites — SoftHyphenPolicy.displayString + GreedyLineBreaker.lines):
    ///   • U+00AD soft-hyphen DELETION (`hyphens: none` rule A, plus the
    ///     breaker's analyze() strip);
    ///   • collapsible-space DELETION or '\n' REPLACEMENT and hard-break
    ///     '\n' INSERTION (the greedy pre-break);
    ///   • hyphen-character INSERTION at a taken break (U+2010 / '-').
    /// The walk advances both strings under exactly that op set and
    /// answers nil the moment they cannot be explained by it — the label
    /// then renders the fold UN-styled (degraded style, never wrong
    /// glyphs, logged). Offsets are Character counts; returns the
    /// transformed offset for each original offset 0...count (inclusive
    /// end sentinel). Twin: InlineSpanRing.kt `alignment`.
    ///
    /// Wave 52 (lane L9, F4) adds ONE more surgery, tried only when the op
    /// set above cannot explain the string (every pre-wave-52 answer is
    /// byte-identical): the drawn-marker clamp's `kept lines + "…"` — see
    /// `clampedAlignment`.
    static func alignment(original: String, transformed: String) -> [Int]? {
        // The plain op set first — the wave-47 walk, unchanged — then the
        // clamp's hidden tail (nil when no marker ends the string).
        walk(original: original, transformed: transformed, hideTail: false)
            ?? clampedAlignment(original: original, transformed: transformed)
    }

    /// Wave 52 (lane L9, F4) — the drawn-marker CLAMP's surgery. The label
    /// renders a clamped run as `kept lines + "…"` (GreedyLineBreaker
    /// .clampLines): every original character past the kept prefix is
    /// HIDDEN — css-overflow-4 §4.2 hides content at the end of the last
    /// line, at soft wrap opportunities, to make room for the ellipsis —
    /// and the marker is inserted. Without this arm the walk ran off the
    /// end of the prefix and answered nil, so block-ellipsis-032's green
    /// bold member would render un-styled (the seam's fallback) the moment
    /// the clamp baked its marker. Hidden characters map onto the marker's
    /// offset, so a wholly hidden member (032's red pre-wrap band) styles
    /// nothing; the end sentinel stops BEFORE the marker, which is styled
    /// as the block container's own anonymous inline (css-overflow-4
    /// §4.2), never as a member's. Twin: InlineSpanRing.kt
    /// `clampedAlignment`.
    private static func clampedAlignment(original: String, transformed: String) -> [Int]? {
        // The ONE marker string the clamp bakes (css-overflow-4 §4.2 `auto`).
        let marker = GreedyLineBreaker.blockEllipsisMarker
        // No trailing marker → no clamp surgery to explain: stay unalignable.
        guard transformed.hasSuffix(marker) else { return nil }
        // Align against the kept prefix; whatever the prefix leaves is hidden.
        return walk(original: original,
                    transformed: String(transformed.dropLast(marker.count)),
                    hideTail: true)
    }

    /// The alignment walk proper — see `alignment`; `hideTail` admits the
    /// clamp's hidden tail once the transformed string is exhausted.
    private static func walk(original: String, transformed: String, hideTail: Bool) -> [Int]? {
        let orig = Array(original)
        let trans = Array(transformed)
        var map = [Int](repeating: 0, count: orig.count + 1)
        var i = 0
        var j = 0
        while i < orig.count {
            let oc = orig[i]
            // Verbatim character — the overwhelming common case.
            if j < trans.count, oc == trans[j] {
                map[i] = j; i += 1; j += 1
                continue
            }
            // A collapsible space rewritten as the break it became.
            if oc == " ", j < trans.count, trans[j] == "\n" {
                map[i] = j; i += 1; j += 1
                continue
            }
            // Wave 60: a tab drawn as one wide space (TabStops).
            if oc == "\t", j < trans.count, trans[j] == " " {
                map[i] = j; i += 1; j += 1
                continue
            }
            // Deleted original char: collapsed space or stripped shy, or a
            // space that hangs at a line end (HangingSpaces.drawn, wave 58).
            if oc == " " || oc == "\u{00AD}" || HangingSpaces.fitting(String(oc)).isEmpty {
                map[i] = j; i += 1
                continue
            }
            // Inserted transformed char: a hard break or the
            // materialized hyphen (UA U+2010, ASCII '-').
            if j < trans.count, trans[j] == "\n" || trans[j] == "\u{2010}" || trans[j] == "-" {
                j += 1
                continue
            }
            // Wave 52 (lane L9, F4): past the clamp's kept prefix every
            // original char is hidden — it maps onto the marker's offset.
            if hideTail, j >= trans.count {
                map[i] = j; i += 1
                continue
            }
            // Anything else is surgery this map does not model.
            return nil
        }
        map[orig.count] = trans.count
        return map
    }
}
