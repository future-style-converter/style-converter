//
//  UprightLineMetrics.swift
//  StyleEngine/typography/writing — wave 56 (lane L16, U2): the two numbers
//  an upright vertical line needs.
//
//  In a horizontal line the line box is `line-height` tall and a glyph
//  advances by its own width. An UPRIGHT vertical line (css-writing-modes-4
//  §5.1) turns both: the line box is `line-height` WIDE and a glyph advances
//  DOWN by its em box (ascent + descent, the length the `ch` unit measures
//  there too). The upright layout read both off a horizontally laid-out glyph,
//  so `line-height: 5ch` made ch-units-vrl-001's green cell one glyph wide
//  instead of 120, and five digits stacked to 121 px instead of 120.
//
//  Compose twin: typography/text/UprightLineMetrics.kt.
//

import Foundation

struct UprightLineMetrics: Equatable {
    /// How far one glyph moves the line down, or nil to keep reading it off
    /// the glyph's own box.
    var advancePx: CGFloat? = nil
    /// How wide one column is, or nil to keep the widest glyph.
    var lineBoxPx: CGFloat? = nil

    /// Nothing known: the layout measures its glyphs, as it always did.
    static let none = UprightLineMetrics()

    /// The metrics of a run, or `none` unless the author asked for upright
    /// glyphs. A `mixed` run is upright only because of its characters (CJK,
    /// fullwidth); those come from a fallback face whose advance the primary
    /// font cannot answer, so they keep measuring themselves.
    ///
    /// - Parameters:
    ///   - emBoxPx: the primary font's upright advance, or nil.
    ///   - lineHeightPx: the used line height, or nil when there is none.
    static func of(writingMode: WritingModeValue, textOrientation: TextOrientationValue,
                   emBoxPx: Double?, lineHeightPx: CGFloat?) -> UprightLineMetrics {
        // The same condition under which `ch` measures the em box.
        guard VerticalInlineAxis.chAdvanceIsVertical(writingMode: writingMode,
                                                     textOrientation: textOrientation) else { return .none }
        // A missing or degenerate measurement falls back per field.
        func whole(_ v: Double?) -> CGFloat? {
            guard let v, v.isFinite, v > 0 else { return nil }
            return CGFloat(v.rounded())
        }
        return UprightLineMetrics(advancePx: whole(emBoxPx), lineBoxPx: whole(lineHeightPx.map(Double.init)))
    }

    /// Wave 57 (L6 U2) — the metrics of a `text-orientation: mixed` run whose
    /// glyphs are upright by nature (CJK, kana): each advances by 1em, and the
    /// line is `line-height` wide (css-writing-modes-4 §5.1.2). Nil for any other
    /// run, and for one with white space in it: that is set sideways and does not
    /// advance by 1em.
    static func ofMixed(writingMode: WritingModeValue, textOrientation: TextOrientationValue,
                        text: String, emPx: CGFloat, lineHeightPx: CGFloat?) -> UprightLineMetrics? {
        guard textOrientation == .mixed, !text.contains(where: \.isWhitespace),
              // Wave 59: a shape comes from a face without vertical metrics; `ofShape` has it.
              !text.unicodeScalars.contains(where: VerticalTextFlow.isShape),
              VerticalTextFlow.runOrientation(writingMode: writingMode, textOrientation: .mixed,
                                              text: text) == .upright else { return nil }
        return UprightLineMetrics(advancePx: emPx > 0 ? emPx.rounded() : nil,
                                  lineBoxPx: lineHeightPx.flatMap { $0 > 0 ? $0.rounded() : nil })
    }

    /// Wave 59 (L5 U1) — the metrics of geometric shapes under
    /// `text-orientation: mixed`: upright (UAX #50 `U`), but their face has no
    /// vertical metrics, so each advances by the em box of the line's font, as
    /// every glyph does under `upright`. Nil for any other run.
    static func ofShape(textOrientation: TextOrientationValue, text: String, emBoxPx: () -> Double?,
                        lineHeightPx: CGFloat?) -> UprightLineMetrics? {
        guard textOrientation == .mixed, !text.isEmpty,
              text.unicodeScalars.allSatisfy(VerticalTextFlow.isShape) else { return nil }
        let advance = emBoxPx().flatMap { $0.isFinite && $0 > 0 ? CGFloat($0.rounded()) : nil }
        return UprightLineMetrics(advancePx: advance,
                                  lineBoxPx: lineHeightPx.flatMap { $0 > 0 ? $0.rounded() : nil })
    }

    /// The magnitude of a `line-height: <n>ch` wire, or nil for any other
    /// shape. The wire nests the length one level deeper than other
    /// properties: `{"original":{"type":"length","original":{"v":5,"u":"CH"}}}`.
    static func chLineHeight(_ data: IRValue?) -> Double? {
        // Only the length envelope is ours; numbers and `normal` are not.
        guard let length = data?["original"], length["type"]?.stringValue == "length",
              let pair = length["original"],
              pair["u"]?.stringValue?.uppercased() == "CH" else { return nil }
        return pair["v"]?.doubleValue
    }

    /// The used pixels of a `ch` line-height, or nil when the last LineHeight
    /// declaration is not one. Every other unit is resolved upstream; `ch` was
    /// dropped because it needs the font AND the inline axis (css-values-4
    /// §6.1.1), which only the style builder holds together.
    ///
    /// - Parameter chPx: the style's measured `ch`, read only when needed.
    static func usedChLineHeight(_ properties: [IRProperty], fontSizePx: Double,
                                 chPx: () -> Double?) -> CGFloat? {
        // Last declaration wins, like every other extractor.
        guard let factor = chLineHeight(properties.last { $0.type == "LineHeight" }?.data) else { return nil }
        // css-values-4 §6.1.1: 0.5em stands in for an unmeasurable face.
        return CGFloat(factor * (chPx() ?? 0.5 * fontSizePx))
    }
}
