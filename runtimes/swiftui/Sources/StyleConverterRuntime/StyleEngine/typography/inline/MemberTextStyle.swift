//
//  MemberTextStyle.swift
//  StyleEngine/typography/inline — wave 60 (inherited-text-properties-refuse-inline-member).
//
//  The declarations of an inline member the styled-span ring refused by name, so
//  that one of them cost the whole sentence its line: `letter-spacing`,
//  `font-variant-caps`, `line-height`, `font-family`, and everything that does
//  nothing on an inline box or only repeats what the line has.
//
//  Three answers (InlineSpanRing.admit asks before its own table):
//   - inert: the value the line has anyway (css-cascade-5 §7.1), or a property
//     an inline box does not take: sizes (CSS 2.1 §10.2, §10.5), `overflow`
//     and `text-align` (block containers), `direction` without `unicode-bidi`
//     (§9.10);
//   - read: it goes into the span's `Text` and the label draws it;
//   - nil: not known here, the ring decides.
//
//  Twin: typography/inline/MemberTextStyle.kt on Compose, same lists.
//

import CoreGraphics

enum MemberTextStyle {

    /// A member's own `line-height`: a factor of its own size, or px.
    enum Line: Equatable { case factor(CGFloat), px(CGFloat) }

    /// What a member declares beyond the ring's older fields.
    struct Values: Equatable {
        var line: Line?
        /// `line` is above the paragraph's: its line box is higher (LineRows).
        var tall = false
        /// Letter spacing, px plus a factor of the PARAGRAPH's font size.
        var trackPx: CGFloat?
        var trackEm: CGFloat?
        var smallCaps: DrawnSmallCaps.Letters?
        /// `font-family`, as declared.
        var family: IRProperty?
        /// Its OpenType features (FaceFeatures).
        var features: [FaceFeature] = []

        /// Do these change how wide the member is drawn?
        var changesWidth: Bool { trackPx != nil || trackEm != nil || smallCaps != nil || family != nil || !features.isEmpty }

        /// A nested member's values over those of the member around it.
        func over(_ outer: Values) -> Values {
            let tracked = trackPx != nil || trackEm != nil
            return Values(line: line ?? outer.line, tall: line == nil ? outer.tall : tall,
                          trackPx: tracked ? trackPx : outer.trackPx,
                          trackEm: tracked ? trackEm : outer.trackEm,
                          smallCaps: smallCaps ?? outer.smallCaps,
                          family: family ?? outer.family, features: outer.features + features)
        }

        func trackingPx(paragraph: CGFloat) -> CGFloat? {
            guard trackPx != nil || trackEm != nil else { return nil }
            return (trackPx ?? 0) + (trackEm ?? 0) * paragraph
        }
    }

    enum Answer: Equatable { case inert, read, refused(String) }

    /// Sizes and overflow: no effect on a box that is `display: inline`.
    private static let notForInline: Set<String> = [
        "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight",
        "BlockSize", "InlineSize", "MinBlockSize", "MinInlineSize", "MaxBlockSize", "MaxInlineSize",
        "OverflowX", "OverflowY", "TextAlign", "TextAlignLast", "TextIndent", "Cursor", "TextOverflow",
    ]

    /// Inherited values that say the same thing on a member as on its line. Not
    /// the size (relative) nor the slant and weight (the tag's own rule is below them).
    private static let sameAsLine: Set<String> = [
        "FontFamily", "LetterSpacing", "WordSpacing", "LineHeight", "WhiteSpace", "TextTransform",
        "FontVariantCaps", "Direction", "WordBreak", "OverflowWrap", "TextWrap", "Color",
    ]

    /// - Parameters:
    ///   - all: the member's whole list.
    ///   - fontPx, fontEm: the member's own size, px or a factor of the line's.
    static func answer(_ prop: IRProperty, among all: [IRProperty], tag: String, host: [IRProperty],
                       into values: inout Values) -> Answer? {
        if notForInline.contains(prop.type) { return .inert }
        if sameAsLine.contains(prop.type), repeats(prop, host), !(PhraseMember.isMono(tag) && prop.type == "FontFamily") {
            return .inert
        }
        switch prop.type {
        case "Color":
            // `inherit` and `currentcolor` are the line's own ink.
            let word = prop.data["original"]?.stringValue?.lowercased()
            return prop.data["srgb"] == nil && ["inherit", "unset", "currentcolor"].contains(word ?? "") ? .inert : nil
        case "TextTransform":
            // The fold writes the letters (MemberCase).
            return MemberCase.of([prop]) == .refused ? nil : .inert
        case "Direction":
            return all.contains { $0.type == "UnicodeBidi" } && MemberBidi.override(all) == nil ? nil : .inert
        case "LetterSpacing":
            guard let own = spacing(prop.data) else { return .refused("member-prop:LetterSpacing-unresolved") }
            let size = InlineSpanRing.fontSize(all)
            // The em of the property is the member's own size, kept as a share of the line's.
            if let em = own.em {
                if let px = size.px { values.trackPx = em * px } else { values.trackEm = em * (size.em ?? 1) }
            } else {
                values.trackPx = own.px
            }
            return .read
        case "FontVariantCaps":
            if let letters = DrawnSmallCaps.letters([prop]) { values.smallCaps = letters; return .read }
            switch ValueExtractors.extractKeyword(prop.data).map(ValueExtractors.normalize) {
            // The ring cannot take the line's small capitals away again.
            case "NORMAL": return DrawnSmallCaps.letters(host) == nil ? .inert : nil
            default: return nil
            }
        case "LineHeight":
            // One that is higher than the line makes the line higher; the fold keeps the paragraph's.
            if isHigher(prop, all, host) { return .refused("member-prop:LineHeight-higher") }
            if let factor = prop.data["multiplier"]?.doubleValue { values.line = .factor(CGFloat(factor)); return .read }
            if let px = ClampReads.px(prop.data) { values.line = .px(px); return .read }
            return nil
        case "FontFamily":
            if PhraseMember.isMono(tag), PhraseMember.namesMono(prop) { return nil }
            values.family = prop
            return .read
        case "FontFeatureSettings", "FontVariantNumeric", "FontVariantPosition", "FontVariantEastAsian", "FontKerning":
            let own = FaceFeatures.of([prop])
            if own.isEmpty { return nil }
            values.features += own
            return .read
        default:
            return nil
        }
    }

    private static func isHigher(_ prop: IRProperty, _ own: [IRProperty], _ host: [IRProperty]) -> Bool {
        func used(_ line: IRValue, _ size: CGFloat) -> CGFloat? {
            ClampReads.px(line) ?? line["multiplier"]?.doubleValue.map { CGFloat($0) * size }
        }
        let hostPx = ClampReads.fontPx(host, parent: 16) ?? 16
        let size = InlineSpanRing.fontSize(own)
        guard let mine = used(prop.data, size.px ?? (size.em ?? 1) * hostPx),
              let line = host.last(where: { $0.type == "LineHeight" }).flatMap({ used($0.data, hostPx) }) else { return false }
        return mine > line + 0.5
    }

    private static func repeats(_ prop: IRProperty, _ host: [IRProperty]) -> Bool {
        host.last { $0.type == prop.type }?.data == prop.data
    }

    /// `letter-spacing`: px, or an em of the element's own size. An em arrives
    /// with `px: 0` beside it, so the original is read first.
    private static func spacing(_ data: IRValue) -> (px: CGFloat?, em: CGFloat?)? {
        if let inner = data["original"]?["original"], inner["u"]?.stringValue?.uppercased() == "EM",
           let v = inner["v"]?.doubleValue { return (nil, CGFloat(v)) }
        if let px = data["px"]?.doubleValue { return (CGFloat(px), nil) }
        return nil
    }
}
