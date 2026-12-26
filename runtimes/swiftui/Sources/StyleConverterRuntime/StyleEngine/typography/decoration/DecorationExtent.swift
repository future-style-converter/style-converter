//
//  DecorationExtent.swift
//  StyleEngine/typography/decoration — wave 57, lane L3.
//
//  What ONE decorating box says about its own line: which part of the run it
//  covers, its `text-decoration-inset`, and its own offset, thickness and
//  style.
//
//  TWIN of runtimes/compose/…/typography/DecorationExtent.kt — same fields,
//  same units, same parse table. Change one, change both.
//
//  A paragraph used to know only "underline, blue": every line ran under the
//  whole text and used the paragraph's own thickness, offset and size
//  (css-text-decor/text-decoration-inset-001 underlined the sentence instead
//  of one word).
//

import CoreGraphics
import Foundation

/// A length of css-text-decor-4 §2.4 / §2.5 / §2.6, kept as the sum of its
/// units because only the painter knows the box's font size.
struct DecorationLength: Equatable {
    var px: CGFloat = 0
    /// Factor of the DECORATING BOX's font size (css-values-4 §6.1.1).
    var em: CGFloat = 0
    /// Factor of the advance of "0".
    var ch: CGFloat = 0
    /// `auto` / `from-font`: the runtime's own font-derived value.
    var isAuto = false

    static let zero = DecorationLength()
    static let auto = DecorationLength(isAuto: true)

    func resolve(fontSizePx: CGFloat, chPx: CGFloat) -> CGFloat {
        let fromFont = em * fontSizePx
        return px + fromFont + ch * chPx
    }

    /// One authored token; nil when this table cannot read it (the caller
    /// reports it and keeps the initial value).
    static func parse(_ token: String) -> DecorationLength? {
        let t = token.trimmingCharacters(in: .whitespaces).lowercased()
        // `from-font` needs the face's own underline metrics, which neither
        // native text API hands out; `auto` is the closest value.
        if t == "auto" || t == "from-font" { return .auto }
        // One number, then its unit (no exponent in authored lengths).
        let unitStart = t.firstIndex { $0.isLetter || $0 == "%" } ?? t.endIndex
        guard let value = Double(t[..<unitStart]) else { return nil }
        let v = CGFloat(value)
        switch t[unitStart...] {
        case "px": return DecorationLength(px: v)
        case "em": return DecorationLength(em: v)
        // A percentage thickness or offset is of 1em (§2.4, §2.5).
        case "%": return DecorationLength(em: v / 100)
        // 16 px: the root size every other extractor assumes.
        case "rem": return DecorationLength(px: v * 16)
        case "ch": return DecorationLength(ch: v)
        case "pt": return DecorationLength(px: v * 96 / 72)
        // Only zero may go without a unit (css-values-4 §6).
        case "": return v == 0 ? .zero : nil
        default: return nil
        }
    }
}

/// See the file header. The defaults describe a box around the whole run that
/// declares nothing.
struct DecorationExtent: Equatable {
    /// CHARACTER offsets into the run's text (the wire's UTF-16 offsets are
    /// converted by DecorationWire); nil = the whole run.
    var start: Int? = nil
    var end: Int? = nil
    /// §2.6: how far the first / last end of the line moves inwards.
    var insetStart: DecorationLength = .zero
    var insetEnd: DecorationLength = .zero
    /// Nil = the paragraph's own declaration holds for these three.
    var style: DecorationOps.LineStyle? = nil
    var thickness: DecorationLength? = nil
    var underlineOffset: DecorationLength? = nil
    /// The box's font size, as px or as a factor of the paragraph's; the
    /// automatic thickness and the em lengths follow it, not the paragraph.
    var fontSizePx: CGFloat? = nil
    var fontSizeEm: CGFloat = 1
    /// The box's own `super` / `sub` shift. A line follows ITS box, never the
    /// shifted words inside it (css-text-decor-3 §2.1).
    var shift: InlineSpanRing.VerticalShift? = nil
    /// `box-decoration-break: clone`: the inset applies to every fragment.
    var clone = false

    func boxFontSizePx(paragraph: CGFloat) -> CGFloat {
        fontSizePx ?? fontSizeEm * paragraph
    }
}
