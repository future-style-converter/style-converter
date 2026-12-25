//
//  CellScrollerHeight.swift
//  Wave 57 (lane L10, U5) — a percentage-height SCROLL CONTAINER in a table
//  cell whose own height is auto.
//
//  css-tables-3 §3.10 lays a cell out twice. While the row height is being
//  found such a scroller counts as 0 high (it can scroll, so it asks for no
//  room), with its min-height as the floor; the percentage is then taken of the
//  finished cell. In a cell of nothing else both passes give the same number:
//  the min-height. The runtimes have one pass, where a percentage of an auto
//  height is `auto`, so the box took its content's height instead
//  (css-tables/height-distribution/percentage-sizing-of-table-cell-007 painted
//  a 100x200 green box where Chrome shows 100x100).
//
//  The settled height is written onto the box. A cell WITH a height settles the
//  percentage elsewhere (percentage-sizing-of-table-cell-children-003 … -006
//  are right today) and a box that does not scroll keeps its content height, so
//  both stay as they are. Capture-gated by the caller. Twin of the Compose
//  CellScrollerHeight.kt.
//

import Foundation

enum CellScrollerHeight {

    /// Any of these on the cell can make its height definite: not this unit's case.
    private static let cellHeights: Set<String> = ["Height", "BlockSize", "MinHeight", "MinBlockSize"]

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

    /// The in-flow children `cell` really lays out: its only child with the
    /// settled height, every other list as it is.
    static func childBoxes(of cell: IRComponent, _ flow: [IRComponent]) -> [IRComponent] {
        // Company in the cell makes it taller than the floor, and the second pass then differs.
        guard flow.count == 1, (cell.children ?? []).count == 1,
              let px = settledPx(flow[0]),
              TableBoxTree.roleOf(cell.properties, sourceTag: cell.meta?.sourceTag) == .cell,
              !cell.properties.contains(where: { cellHeights.contains($0.type) }),
              (cell.text ?? "").allSatisfy(\.isWhitespace) else { return flow }
        let height = IRProperty(type: "Height",
                                data: .object(["type": .string("length"), "px": .double(px)]))
        return [flow[0].withProperties(flow[0].properties.map { $0.type == "Height" ? height : $0 })]
    }
}
