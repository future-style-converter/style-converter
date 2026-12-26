//
//  DecorationInkSkip.swift
//  StyleEngine/typography/decoration — wave 57.
//
//  `text-decoration-skip-ink` for lowered words.
//
//  TWIN of runtimes/compose/…/typography/DecorationInkSkip.kt.
//
//  css-text-decor-4 §2.8: with the initial `auto`, an underline stops where it
//  would cross the ink of the letters. A paragraph's underline keeps its place
//  under the unshifted baseline (§2.1), so it runs through the middle of a
//  `<sub>`, and there Chromium leaves the whole word free: the spaces between
//  its letters are smaller than the clearance (css-text-decor/text-decoration-
//  inset-005 and -006).
//
//  Only those words are modelled. The short gaps around a "g" or "p" standing
//  on the baseline need glyph outlines, which neither native text API hands
//  out; they stay undrawn, as before.
//

import CoreGraphics

enum DecorationInkSkip {

    /// Height of the lower-case letters, in em ("o" of the bundled Inter).
    private static let xHeightEm: CGFloat = 0.5527

    /// One lowered word: its range in the drawn text and the rows of its small
    /// letters, counted downwards from the paragraph's baseline.
    struct Word: Equatable {
        let range: Range<Int>
        let inkTopPx: CGFloat
        let inkBottomPx: CGFloat
    }

    /// False when the author asked for an uninterrupted line.
    static func isOn(_ properties: [IRProperty]) -> Bool {
        let declared = properties.last { $0.type == "TextDecorationSkipInk" }
        return declared.flatMap { ValueExtractors.extractKeyword($0.data) }?.lowercased() != "none"
    }

    /// The lowered words of a paragraph. `spans` index `original`, the result
    /// indexes `drawn`. A text the spans cannot be matched to is drawn without
    /// them (styledSpanText), so nothing is lowered in it.
    static func words(spans: [InlineRunFlow.Span], original: String, drawn: String,
                      fontSizePx: CGFloat) -> [Word] {
        // Almost every label: leave before the two texts are compared.
        guard spans.contains(where: { $0.style.shift != nil }),
              let map = InlineSpanRing.alignment(original: original, transformed: drawn)
        else { return [] }
        return spans.compactMap { span in
            // Raised words stand clear of the line.
            guard let shift = span.style.shift, !shift.up else { return nil }
            // The impossible-range guard styledSpanText applies.
            guard span.start >= 0, span.end < map.count, span.start <= span.end else { return nil }
            let from = map[span.start]
            let to = map[span.end]
            guard from < to else { return nil }
            let size = span.style.fontSizePx ?? (span.style.fontSizeEm ?? 1) * fontSizePx
            // Unrounded, as `baselineOffset` gets it; Android paints whole rows.
            let bottom = -InlineSpanRing.shiftPx(shift, paragraphFontSizePx: fontSizePx)
            return Word(range: from..<to, inkTopPx: bottom - xHeightEm * size, inkBottomPx: bottom)
        }
    }

    /// The words a line of `thickness` crosses whose top is `topPx` under the
    /// baseline.
    static func crossed(_ words: [Word], topPx: CGFloat, thickness: CGFloat) -> [Word] {
        words.filter { topPx < $0.inkBottomPx && topPx + thickness > $0.inkTopPx }
    }

    /// What is left of left..right once the `gaps` are taken out.
    static func parts(left: CGFloat, right: CGFloat,
                      gaps: [(left: CGFloat, right: CGFloat)]) -> [(left: CGFloat, right: CGFloat)] {
        var out: [(left: CGFloat, right: CGFloat)] = []
        // Where the next piece starts.
        var at = left
        for gap in gaps.sorted(by: { $0.left < $1.left }) {
            if gap.left > at { out.append((at, min(gap.left, right))) }
            at = max(at, gap.right)
            if at >= right { return out }
        }
        out.append((at, right))
        return out
    }
}
