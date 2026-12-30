//
//  GapShares.swift
//  StyleEngine/spacing — wave 61 (repair R2: a share and a length together).
//
//  `gap: calc(0.5em + 1%)`, `column-gap: max(3ch, 5%)`, `gap: 5%`: the percentage
//  counts from the content box of the container (css-align-3 §8), and every reader of
//  a gap takes points. So the gap becomes points here, once, before the first of them.
//  Where the box's own size hangs on its content the percentage counts from zero
//  (css-align-3 §8); the points beside it stay.
//
//  `text-indent: 10%` counts from the same width (css-text-3 §8.1). Where nobody knows it
//  before the layout, the containing block's stands for it.
//
//  Twin: spacing/GapShares.kt on Compose.
//

import CoreGraphics

enum GapShares {

    /// `gap` with points for its percentages in a content box of `width` x `height`; nil is not known.
    static func settled(_ gap: GapConfig?, width: CGFloat?, height: CGFloat?) -> GapConfig? {
        guard var out = gap else { return nil }
        if let row = points(out.row, out.rowText, of: height) { out.row = row }
        if let column = points(out.column, out.columnText, of: width) { out.column = column }
        return out
    }

    /// Math with a percentage, for GapExtractor: LengthValue has no form for it.
    static func text(_ value: IRValue) -> String? {
        LengthShare.readable(value).flatMap { $0.contains("%") ? $0 : nil }
    }

    /// The text of an indent with a percentage.
    static func indentText(_ value: IRValue) -> String? {
        if value["type"]?.stringValue == "percentage" { return value["percentage"]?.doubleValue.map { "\($0)%" } }
        return text(value)
    }

    static func indent(_ text: String?, of width: CGFloat) -> CGFloat? { text.flatMap { LengthShare.px($0, of: width) } }

    /// A gap below zero counts as zero (css-values-4 §10.12).
    private static func points(_ value: LengthValue, _ text: String?, of side: CGFloat?) -> LengthValue? {
        if let text { return LengthShare.px(text, of: side ?? 0).map { .exact(px: Double(max(0, $0))) } }
        guard case .relative(let share, .percent, _) = value else { return nil }
        return .exact(px: share * Double(side ?? 0) / 100)
    }
}
