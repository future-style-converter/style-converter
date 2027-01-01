//
//  TableRowStyles.swift
//  Wave 59 (lane L9) — a coloured header row, a striped table, `thead { color }`.
//
//  TableSpanGrid has cells but no boxes for the rows and groups, and refused every table with
//  a style on one. What such a box says reaches the picture only through its cells: its
//  background is painted behind them and nowhere else (CSS 2.1 §17.5.1), and its text
//  properties are inherited. So the cells take it over, unless they say something of their own.
//
//  Twin of the Compose TableRowStyles.kt.
//

import Foundation

enum TableRowStyles {

    /// Inherited text properties, and `vertical-align`, which HTML §15.3.8 makes a cell inherit.
    private static let text: Set<String> = [
        "Color", "FontFamily", "FontStyle", "FontWeight", "FontSize", "TextAlign", "TextTransform", "WhiteSpace", "VerticalAlign",
        "LineHeight", "LetterSpacing",
    ]
    private static let paint = "BackgroundColor"

    /// `table` with those declarations on its cells; unchanged when there are none, or one that cannot move.
    static func onCells(_ table: IRComponent) -> IRComponent {
        guard let kids = table.children, kids.contains(where: { box in
            carries(box) || (box.children ?? []).contains(where: carries)
        }) else { return table }
        var out: [IRComponent] = []
        for box in kids {
            switch role(box) {
            case .row:
                guard let one = row(box, above: []) else { return table }
                out.append(one)
            case .rowGroup:
                let rows = (box.children ?? []).compactMap { row($0, above: moving(box), group: box.id) }
                guard rows.count == box.children?.count ?? 0 else { return table }
                out.append(box.with(properties: stripped(box), children: rows))
            default:
                out.append(box)
            }
        }
        return table.with(properties: table.properties, children: out)
    }

    private static func role(_ c: IRComponent) -> TableBoxTree.Role { TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag) }

    private static func carries(_ c: IRComponent) -> Bool {
        (role(c) == .row || role(c) == .rowGroup) && !moving(c).isEmpty
    }

    /// An `em` size counts from the box that says it: it stays, and the table keeps its path.
    private static func moves(_ p: IRProperty) -> Bool {
        if p.type == paint { return alpha(p) != 0 }
        return text.contains(p.type) && (p.type != "FontSize" || ValueExtractors.extractPx(p.data) != nil)
    }

    private static func moving(_ c: IRComponent) -> [IRProperty] { c.properties.filter(moves) }
    private static func stripped(_ c: IRComponent) -> [IRProperty] { c.properties.filter { !moves($0) } }

    /// Unreadable (`currentColor`) counts as translucent.
    private static func alpha(_ p: IRProperty) -> Double {
        guard case .srgb(_, _, _, let alpha) = extractColor(p.data) else { return 0.5 }
        return Double(alpha)
    }

    /// The row with its own declarations and those of its group on its cells, or nil: two paints lie on each other.
    /// `group` is the box around the row.
    private static func row(_ row: IRComponent, above: [IRProperty], group: String? = nil) -> IRComponent? {
        guard let given = over(moving(row), above) else { return nil }
        // Wave 63: a colour does not follow a cell that sticks alone (StickyTableParts).
        let sticks = StickyLimit.reaches([row])
        var cells: [IRComponent] = []
        for cell in row.children ?? [] {
            // The browser's sheet makes a header cell bold whatever its row says.
            let header = cell.meta?.sourceTag?.lowercased() == "th"
            let handed = given.filter { !header || $0.type != "FontWeight" }
            guard let own = over(cell.properties, handed) else { return nil }
            let used = cell.with(properties: own, children: cell.children)
            cells.append(sticks && takesPaint(cell, handed) ? used.withMeta { $0.groundOf = paints(row) ? row.id : group } : used)
        }
        return row.with(properties: stripped(row), children: cells)
    }

    private static func paints(_ c: IRComponent) -> Bool { c.properties.last { $0.type == paint }.map(alpha) ?? 0 > 0 }

    private static func takesPaint(_ cell: IRComponent, _ handed: [IRProperty]) -> Bool {
        !paints(cell) && handed.contains { $0.type == paint }
    }

    /// `own` and what it leaves of `under`; nil when a translucent `own` background lies on another.
    private static func over(_ own: [IRProperty], _ under: [IRProperty]) -> [IRProperty]? {
        let painted = own.last { $0.type == paint }.map(alpha) ?? 0
        let below = under.contains { $0.type == paint }
        if below && painted > 0 && painted < 1 { return nil }
        let kept = below && painted == 0 ? own.filter { $0.type != paint } : own
        let types = Set(kept.map(\.type))
        return under.filter { !types.contains($0.type) } + kept
    }
}
