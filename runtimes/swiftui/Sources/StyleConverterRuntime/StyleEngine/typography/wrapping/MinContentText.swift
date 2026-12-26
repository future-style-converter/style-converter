//
//  MinContentText.swift
//  StyleEngine/typography/wrapping — wave 57 (lane L4, unit U1-min-content).
//
//  The line breaks of a text box whose width is `min-content`. css-sizing-3
//  §5.1: the min-content inline size is the narrowest width at which nothing
//  overflows once EVERY soft wrap opportunity is taken, i.e. the widest piece
//  of text between two opportunities. MinContentWidthLayout asked the text by
//  proposing one pixel; a word without a space answers that with nothing at
//  all, so WPT css-text/hyphens/hyphens-auto-min-content (`2020-12-12`) was an
//  empty green sliver where the reference has a box holding `2020-` / `12-12`.
//
//  The pieces come from the same fold that breaks every other run
//  (WordBreakOpportunities / GreedyLineBreaker), so width and lines cannot
//  disagree. Pure. Twin: MinContentText.kt.
//

import CoreGraphics
import Foundation

enum MinContentText {

    /// Does this box size its text here? WPT capture only: the committed
    /// fixture baselines (PW_Sizing_Spacing_02) pin the older answer. A run
    /// that may break anywhere (`overflow-wrap: anywhere|break-word`,
    /// `word-break: break-all|break-word`) has one-letter pieces, and keeps it too.
    static func applies(width: LengthValue?, properties: [IRProperty], wptCaptureMode: Bool) -> Bool {
        guard wptCaptureMode, SizeApplierResolve.isMinContent(width) else { return false }
        let wrap = OverflowWrapExtractor.extract(from: properties)?.keyword ?? "normal"
        let breaking = WordBreakExtractor.extract(from: properties)?.keyword ?? "normal"
        // The IR spells keywords with `_` or `-`; compare one spelling.
        return wrap == "normal" && !breaking.replacingOccurrences(of: "_", with: "-").hasPrefix("break-")
    }

    /// The run's lines at its own min-content width, or nil when this module
    /// does not model the run and the caller keeps its previous path.
    /// - Parameters:
    ///   - text: the display string, after text-transform and soft-hyphen policy.
    ///   - hyphenChar: what a taken soft hyphen paints; its width is part of the
    ///     piece it ends (css-text-3 §5.3).
    ///   - measure: single-line advance in the render style.
    static func lines(text: String, hyphenChar: String,
                      measure: (String) -> CGFloat) -> [String]? {
        // A break after a dash, at a zero-width space, between ideographs or in
        // a dictionary script is one the fold cannot place, so the widest piece
        // would come out too wide. Named, then left to the older path.
        guard !text.unicodeScalars.contains(where: { unmodelled($0.value) }) else {
            _ = PropertyTracker.logOnce(
                key: "min-content:unmodelled-opportunity",
                message: "width: min-content — the text breaks at opportunities the fold does not model")
            return nil
        }
        let words = text.split(whereSeparator: { $0 == " " || $0 == "\n" })
        let widths = words.flatMap { pieces(String($0), hyphenChar: hyphenChar) }.map(measure)
        // Nothing to size: an empty or all-space run has no piece.
        guard let widest = widths.max() else { return nil }
        // At exactly that width every piece fits, so no line can overflow.
        return GreedyLineBreaker.lines(text: text, maxWidth: widest, measure: measure,
                                       hyphenChar: hyphenChar)
    }

    /// One word cut at every one of its opportunities, painted hyphens included.
    private static func pieces(_ raw: String, hyphenChar: String) -> [String] {
        var rest = WordBreakOpportunities.analyze(raw)
        var out: [String] = []
        // Always the FIRST remaining op; `split` with no room at all takes it.
        while let cut = WordBreakOpportunities.split(
            rest, ops: rest.ops, after: "", maxWidth: -1, measure: { _ in 0 },
            hyphenChar: hyphenChar, overflowFallback: true) {
            out.append(cut.head)
            rest = cut.tail
        }
        return out + [rest.text]
    }

    /// Characters with a break opportunity the fold leaves out — the same list
    /// as HardHyphenCuts.kt `unmodelled`.
    private static func unmodelled(_ c: UInt32) -> Bool {
        // En/em dash, zero-width space, tab, the Unicode spaces but U+0020.
        if c == 0x2013 || c == 0x2014 || c == 0x200B || c == 0x09 { return true }
        if c == 0x1680 || (0x2000...0x200A).contains(c) || c == 0x205F { return true }
        // Ideographs, kana, Hangul, full-width forms: a break between any two.
        if (0x2E80...0x9FFF).contains(c) || (0xAC00...0xD7AF).contains(c) { return true }
        if (0xF900...0xFAFF).contains(c) || (0xFF00...0xFFEF).contains(c) { return true }
        // Thai, Lao, Myanmar, Khmer: broken by dictionary.
        return (0x0E00...0x0EFF).contains(c) || (0x1000...0x109F).contains(c)
            || (0x1780...0x17FF).contains(c)
    }
}
