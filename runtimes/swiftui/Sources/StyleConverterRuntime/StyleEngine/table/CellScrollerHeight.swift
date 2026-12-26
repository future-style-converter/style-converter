//
//  CellScrollerHeight.swift
//  Wave 57 (lane L10, U5) — a percentage-height SCROLL CONTAINER in a table
//  cell whose own height is auto.
//
//  css-tables-3 §3.10 lays a cell out twice. While the row height is being
//  found such a scroller counts as 0 high (it can scroll, so it asks for no
//  room), with its min-height as the floor; the percentage is then taken of the
//  finished cell. Both passes give the same number, the min-height, when
//  nothing else can make the cell higher: no company in the cell, no second
//  cell in its row, and no height on the cell, its row, its row group or the
//  table. Every other table is left alone. The runtimes have one pass, where a percentage of an auto
//  height is `auto`, so the box took its content's height instead
//  (css-tables/height-distribution/percentage-sizing-of-table-cell-007 painted
//  a 100x200 green box where Chrome shows 100x100).
//
//  The settled height is written onto the box. A cell WITH a height settles the
//  percentage elsewhere (percentage-sizing-of-table-cell-children-003 … -006
//  are right today) and a box that does not scroll keeps its content height, so
//  both stay as they are. Called with the TABLE, which sees all of that.
//
//  LIMIT: a percentage height on the table counts as `auto`, which it is on
//  -007 (its parent has no height). Under a parent WITH one the cell would be
//  higher. Capture-gated by the caller. Twin of the Compose
//  CellScrollerHeight.kt.
//

import Foundation

enum CellScrollerHeight {

    /// Any of these on a cell, a row or a row group can make the cell higher: not this unit's case.
    private static let heights: Set<String> = ["Height", "BlockSize", "MinHeight", "MinBlockSize"]

    /// `overflow` values that make a box a scroll container (css-overflow-3 §3.1).
    private static let scrolls: Set<String> = ["SCROLL", "AUTO", "HIDDEN"]

    /// The value of `type` on `c` (last one wins, as in the cascade).
    private static func value(_ c: IRComponent, _ type: String) -> IRValue? {
        c.properties.last(where: { $0.type == type })?.data
    }

    /// The px height of `c` inside an auto-height cell, or nil when the rule does not hold.
    static func settledPx(_ c: IRComponent) -> Double? {
        // §3.10: scroll containers on the block axis only.
        let overflow = ValueExtractors.normalize(ValueExtractors.extractKeyword(value(c, "OverflowY")))
        guard scrolls.contains(overflow) else { return nil }
        // `relative` is every unresolved unit; the percent is the one that needs a basis here.
        guard case .relative(_, .percent, _) = extractLength(value(c, "Height")) else { return nil }
        guard let floor = value(c, "MinHeight") else { return 0 }               // no floor: nothing holds the box open
        return ValueExtractors.extractPx(floor).map(Double.init)                // % or em floor: not modelled → nil
    }

    /// Declared display first, HTML tag second: the reading of the whole table path.
    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    /// Does `c` declare a height that is neither `auto` nor a percentage?
    private static func hasOwnHeight(_ c: IRComponent) -> Bool {
        heights.contains { type in
            guard let data = value(c, type) else { return false }
            if ValueExtractors.normalize(ValueExtractors.extractKeyword(data)) == "AUTO" { return false }
            if case .relative(_, .percent, _) = extractLength(data) { return false }
            return true
        }
    }

    /// The in-flow children `table` really lays out: its rows with the settled
    /// heights in their cells, every other list as it is.
    static func childBoxes(of table: IRComponent, _ flow: [IRComponent]) -> [IRComponent] {
        guard role(table) == .table, !hasOwnHeight(table) else { return flow }
        return inPart(flow)
    }

    /// The children of a table, row group or row: down to a cell that is alone in its row.
    private static func inPart(_ kids: [IRComponent]) -> [IRComponent] {
        // A taller neighbour would make the row, and with it the finished cell, higher.
        let alone = kids.filter { role($0) == .cell }.count == 1
        return kids.map { kid in
            if kid.properties.contains(where: { heights.contains($0.type) }) { return kid }
            switch role(kid) {
            // Directly in a table or group too: iOS makes no anonymous row (§17.2.1).
            case .cell: return alone ? inCell(kid) : kid
            case .row, .rowGroup: return kid.children.map { kid.withChildren(inPart($0)) } ?? kid
            default: return kid                                                 // captions and columns hold no cell
            }
        }
    }

    /// `cell` with the settled height on its only child, or the cell as it is.
    private static func inCell(_ cell: IRComponent) -> IRComponent {
        // Company in the cell makes it taller than the floor, and the second pass then differs.
        guard let kids = cell.children, kids.count == 1, !ComponentRenderer.isOutOfFlow(kids[0]),
              let px = settledPx(kids[0]),
              (cell.text ?? "").allSatisfy(\.isWhitespace) else { return cell }
        let height = IRProperty(type: "Height",
                                data: .object(["type": .string("length"), "px": .double(px)]))
        return cell.withChildren([
            kids[0].withProperties(kids[0].properties.map { $0.type == "Height" ? height : $0 }),
        ])
    }
}
