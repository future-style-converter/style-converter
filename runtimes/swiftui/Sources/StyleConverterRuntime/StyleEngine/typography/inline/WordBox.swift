// typography/inline — wave 59 (lane L6): an inline-block, inline-flex or
// inline-grid box that holds one word and paints nothing. It stands on the line
// as one piece (CSS 2.1 §9.2.2), and its baseline is its text's
// (css-align-3 §9.1), so it looks exactly like the word itself. The fold refused
// it, and `P<div>AS</div>S` stood on three lines
// (css-display/display-contents-before-after-003).
import Foundation

/// Twin: WordBox.kt, same rules. Pinned by WordBoxTests.
enum WordBox {

    private static let displays: Set<String> = ["INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID"]

    /// What the box may declare besides its `display`: how it places several
    /// items. One word is one item, and the box is as large as the word.
    private static let placing: Set<String> = [
        "FlexDirection", "FlexWrap", "JustifyContent", "AlignItems", "AlignContent", "RowGap", "ColumnGap"]

    /// `member` as a plain `<span>` with the same word, or nil when it is not such a box.
    static func asSpan(_ member: IRComponent) -> IRComponent? {
        if let badge = badge(member) { return badge }
        guard let display = member.properties.last(where: { $0.type == "Display" }),
              let name = ValueExtractors.extractKeyword(display.data)?.uppercased(),
              displays.contains(name),
              // A line may break inside a longer text, but not inside the box.
              let text = member.text, isWord(text),
              member.children?.isEmpty != false, member.pseudos == nil,
              member.meta?.runs?.isEmpty != false, member.meta?.decorations?.isEmpty != false,
              member.meta?.markerText == nil,
              member.properties.allSatisfy({ $0.type == "Display" || InertInitialValue.isBoxSizing($0) || placing.contains($0.type) })
        else { return nil }
        var meta = member.meta ?? IRMeta()
        meta.sourceTag = "span"
        return IRComponent(id: member.id, name: member.name, properties: [], selectors: member.selectors,
                           media: member.media, children: nil, slot: member.slot, text: text,
                           pseudos: nil, meta: meta, variables: member.variables)
    }

    /// Letters and digits of an alphabet: no line can break inside.
    /// Wave 60: a `display: inline-block` member of one word, with a box of its own (a
    /// badge, a counter). It cannot break, so it stands in the line like an inline box
    /// with the same padding and border (CSS 2.1 §10.8.1). Only its vertical padding
    /// makes the line higher: a pixel or two stay inside the line, which is higher than the
    /// small type of a badge; a button's do not, and it is a real box (LineAtom).
    /// A size, a position or a vertical margin of its own needs a real box: refused.
    private static func badge(_ member: IRComponent) -> IRComponent? {
        guard let display = member.properties.last(where: { $0.type == "Display" }),
              ValueExtractors.normalize(ValueExtractors.extractKeyword(display.data)) == "INLINE_BLOCK",
              let text = member.text, isWord(text),
              member.children?.isEmpty != false, member.pseudos == nil,
              member.meta?.runs?.isEmpty != false, member.meta?.markerText == nil,
              member.properties.contains(where: { $0.type.hasPrefix("Padding") || $0.type == "BackgroundColor" }),
              !member.properties.contains(where: { ownSize.contains($0.type) && !InertInitialValue.holds($0) }),
              !isTall(member)
        else { return nil }
        // The box is the member's own; the word is not underlined by a line around it.
        // `vertical-align: middle` puts the middle of the badge half an `x` over the baseline
        // (CSS 2.1 §10.8.1). For a badge in smaller type that is its own baseline within half
        // a pixel: 0.27 em of the line against 0.36 em of the badge.
        let smaller = member.properties.contains { $0.type == "FontSize" }
        let kept = member.properties.filter {
            $0.type != "Display" && !ownSize.contains($0.type) && !(smaller && isMiddle($0))
        }
        return member.withProperties(kept)
    }

    /// Does the box reach more than two pixels above or below its line of text?
    private static func isTall(_ member: IRComponent) -> Bool {
        ["Top", "Bottom"].contains { side in
            func px(_ type: String) -> Double {
                member.properties.last { $0.type == type }.flatMap { ValueExtractors.extractPx($0.data) }.map { Double($0) } ?? 0
            }
            let border = member.properties.contains { $0.type == "Border\(side)Style" } ? px("Border\(side)Width") : 0
            return px("Padding\(side)") + border > 2
        }
    }

    /// The line height inside `member` when it is a badge, in px; nil for `normal`.
    static func linePx(_ member: IRComponent, style: InlineSpanRing.Style, host: [IRProperty]) -> CGFloat? {
        guard badge(member) != nil else { return nil }
        let line = LineHeightExtractor.extract(from: host)
        switch style.own.line {
        case .px(let px)?: return px
        case .factor(let factor)?: return factor * fontPx(style, host)
        case nil: return line?.isNormalKeyword == true ? nil : line?.px ?? line?.multiplier.map { $0 * fontPx(style, host) }
        }
    }

    private static func fontPx(_ style: InlineSpanRing.Style, _ host: [IRProperty]) -> CGFloat {
        style.fontSizePx ?? (style.fontSizeEm ?? 1) * (ClampReads.fontPx(host, parent: 16) ?? 16)
    }

    private static func isMiddle(_ p: IRProperty) -> Bool {
        p.type == "VerticalAlign" && ValueExtractors.normalize(p.data["value"]?.stringValue) == "MIDDLE"
    }

    private static let ownSize: Set<String> = [
        "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight", "InlineSize", "BlockSize",
        "Position", "OverflowX", "OverflowY", "MarginTop", "MarginBottom", "Transform", "WritingMode"]

    static func isWord(_ text: String) -> Bool {
        !text.isEmpty && text.unicodeScalars.allSatisfy { s in
            (0x30...0x39).contains(s.value) || (0x41...0x5A).contains(s.value)
                || (0x61...0x7A).contains(s.value) || (0xC0...0x24F).contains(s.value)
        }
    }
}
