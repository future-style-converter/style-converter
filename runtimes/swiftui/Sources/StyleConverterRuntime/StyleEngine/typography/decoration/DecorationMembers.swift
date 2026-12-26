//
//  DecorationMembers.swift
//  StyleEngine/typography/decoration — wave 58, lane L12.
//
//  The words of a paragraph that stand on a baseline or in a font size of
//  their own, for the lines that follow the letters.
//  TWIN: DecorationMembers.kt.
//
//  An underline runs level under the whole box; an overline and a line-through
//  follow each word (css-text-decor-4 §2.1 leaves it to the browser,
//  css-text-decor/text-decoration-color shows Chrome's choice: a `<sub>` inside
//  a struck-through box is struck through its own middle).
//
//  ORACLE: Chrome 155, a word in `<sub>`, `<sup>`, at 50 % and at 150 % inside
//  a 16, 32 and 50 px box. Both lines hang on the TOP of the word's own text:
//  the overline ends on it, the strike lies two thirds of the BOX's ascent
//  below it. The thickness is the box's everywhere.
//

import CoreGraphics

enum DecorationMembers {

    /// One such word: its range in the drawn text, its font size and how far
    /// it is raised (negative: lowered).
    struct Member: Equatable {
        let range: Range<Int>
        let sizePx: CGFloat
        let risePx: CGFloat
    }

    /// The members among `spans`, which index `original`, placed in `drawn`;
    /// none when the two texts do not match.
    static func of(original: String, drawn: String, spans: [InlineRunFlow.Span],
                   fontSizePx: CGFloat) -> [Member] {
        let own = spans.filter { $0.style.shift != nil || $0.style.fontSizePx != nil || $0.style.fontSizeEm != nil }
        guard !own.isEmpty,
              let map = InlineSpanRing.alignment(original: original, transformed: drawn) else { return [] }
        return own.compactMap { span in
            guard span.start >= 0, span.start <= span.end, span.end < map.count,
                  map[span.start] < map[span.end] else { return nil }
            let size = span.style.fontSizePx ?? (span.style.fontSizeEm ?? 1) * fontSizePx
            // Unrounded, as `baselineOffset` gets it; Android paints whole rows.
            let rise = span.style.shift.map { InlineSpanRing.shiftPx($0, paragraphFontSizePx: fontSizePx) }
            return Member(range: map[span.start]..<map[span.end], sizePx: size, risePx: rise ?? 0)
        }
    }

    /// from..<to cut where a member begins or ends, each part with its member.
    static func pieces(from: Int, to: Int, members: [Member]) -> [(range: Range<Int>, member: Member?)] {
        let ends = members.flatMap { [$0.range.lowerBound, $0.range.upperBound] }
        let inside = Set(ends.filter { $0 > from && $0 < to })
        let cuts = ([from] + inside.sorted() + [to])
        return zip(cuts, cuts.dropFirst()).map { a, b in
            // The innermost member wins: it comes later in the list.
            (a..<b, members.last { $0.range.lowerBound <= a && $0.range.upperBound >= b })
        }
    }

    /// Top of an overline or a line-through on a word whose face has the
    /// ascent `ascentPx`, standing on `baseline`; `boxAscentPx` belongs to the
    /// box that draws the line. Both ascents in whole pixels.
    static func top(kind: DecorationColorOps.LineKind, baseline: CGFloat, ascentPx: CGFloat,
                    boxAscentPx: CGFloat, thickness: CGFloat) -> CGFloat {
        // The line's place on the box's own letters, carried over from top of
        // text to top of text.
        let onBox = DecorationLineRules.top(kind: kind, ascentPx: boxAscentPx, thickness: thickness,
                                            underlineOffsetPx: nil)
        return onBox + boxAscentPx + baseline - ascentPx
    }
}
