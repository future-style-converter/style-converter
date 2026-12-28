//
//  MulticolBreakRules.swift
//  StyleEngine/columns — wave 60, round 8.
//
//  What a text block in columns says about the break in it or beside it: a forced break (css-break-3 §3.1),
//  `break-inside: avoid`, `orphans` and `widows` (§3.3), and the columns of a known height with a row of columns under
//  them (`column-height`, css-multicol-2 §5). MulticolParagraphs cuts by it.
//
//  Twin: the round-8 half of MulticolLinesDown.kt on Compose.
//

import CoreGraphics

struct MulticolBreakRules: Equatable {
    var before = false, after = false, whole = false
    var orphans = 2, widows = 2

    /// Columns of `column-height`; `gap` is set when they go on in a next row.
    struct Row: Equatable { var height: Double, gap: Double? }

    private static let forced: Set<String> = ["COLUMN", "PAGE", "ALWAYS", "ALL", "LEFT", "RIGHT", "RECTO", "VERSO"]
    private static let types: Set<String> = ["BreakBefore", "BreakAfter", "BreakInside", "Orphans", "Widows"]

    private static func word(_ c: IRComponent, _ type: String) -> String {
        guard let data = c.properties.last(where: { $0.type == type })?.data else { return "" }
        return ValueExtractors.normalize(data["type"]?.stringValue ?? ValueExtractors.extractKeyword(data))
    }

    /// `avoid` beside a block is not modelled.
    static func reads(_ c: IRComponent) -> Bool {
        !["BreakBefore", "BreakAfter"].contains { word(c, $0).hasPrefix("AVOID") }
    }

    /// `orphans` and `widows` inherit from `parent`.
    static func of(_ c: IRComponent, parent: IRComponent) -> MulticolBreakRules {
        func count(_ type: String) -> Int {
            let said = c.properties.last { $0.type == type } ?? parent.properties.last { $0.type == type }
            let number = said.flatMap { $0.data.doubleValue ?? $0.data["value"]?.doubleValue }
            return max(1, Int((number ?? 2).rounded()))
        }
        return MulticolBreakRules(before: forced.contains(word(c, "BreakBefore")), after: forced.contains(word(c, "BreakAfter")),
                                  whole: word(c, "BreakInside").hasPrefix("AVOID"), orphans: count("Orphans"), widows: count("Widows"))
    }

    /// Does the container or one of its blocks have such a rule?
    static func holds(_ box: IRComponent, _ blocks: [IRComponent]) -> Bool {
        box.properties.contains { ["Orphans", "Widows", "ColumnHeight"].contains($0.type) }
            || blocks.contains { $0.properties.contains { types.contains($0.type) } }
            || blocks.contains { $0.id == box.id + "#line" }
    }

    /// The columns of `box` with a `column-height`, or nil. `row-gap: normal` is 1em.
    static func row(_ box: IRComponent, fontPx: CGFloat) -> Row? {
        func px(_ type: String) -> CGFloat? { ValueExtractors.extractPx(box.properties.last { $0.type == type }?.data) }
        guard let height = px("ColumnHeight"), height > 0 else { return nil }
        return Row(height: Double(height), gap: word(box, "ColumnWrap") == "NOWRAP" ? nil : Double(px("RowGap") ?? fontPx))
    }
}
