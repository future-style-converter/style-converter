//
//  TrackPaintsNothing.swift
//  StyleEngine/table — wave 60 (a-row-with-a-pointer-loses-its-cells).
//
//  The slot table has cells but no boxes for rows, groups and columns, so it refuses a
//  table when one of them declares something that would be lost. `tr { cursor: pointer }`
//  loses nothing. Neither do a counter (its number is in the text already), a rule for
//  pages, or a transition, which only says how a later change looks. Neither does
//  `overflow: auto` (TableOverflow), which took the columns away.
//
//  Twin: TableSpanGrid.paintsNothing on Compose. Not the same list: `background: none` is
//  only there, `will-change`, `opacity: 1`, `relative` and what sticks are only here.
//

import Foundation

enum TrackPaintsNothing {

    private static let types: Set<String> = [
        "Cursor", "CounterReset", "CounterIncrement", "CounterSet", "UserSelect", "PointerEvents", "TouchAction", "WillChange",
        "BreakInside", "BreakBefore", "BreakAfter", "PageBreakInside", "PageBreakBefore", "PageBreakAfter",
    ]

    /// Does `p`, on the row, group or column `box`, neither paint nor move anything?
    static func holds(_ p: IRProperty, on box: IRComponent) -> Bool {
        if isSticky(p, on: box) || types.contains(p.type) || TableOverflow.doesNothing(p) || p.type.hasPrefix("Transition") || InertInitialValue.holds(p) { return true }
        switch p.type {
        case "Opacity": return (p.data["alpha"] ?? p.data).doubleValue == 1
        // Without a side to move to, `relative` is only the anchor of a placed child (CSS 2.1 §10.1).
        case "Position": return keyword(p) == "RELATIVE" && !LineFold.hasInset(box) && !holdsPlaced(box)
        default: return false
        }
    }

    /// Wave 63: that is for its cells to do (StickyTableParts).
    static func isSticky(_ p: IRProperty, on box: IRComponent) -> Bool {
        guard p.type == "Position" || p.type == "ZIndex" || StickyInsets.types.contains(p.type),
              let position = box.properties.last(where: { $0.type == "Position" }), keyword(position) == "STICKY" else { return false }
        return !StickyTableParts.holdsAbsolute(box, PlacedInForce())
    }

    private static func holdsPlaced(_ box: IRComponent) -> Bool {
        (box.children ?? []).contains { ComponentRenderer.isOutOfFlow($0) || holdsPlaced($0) }
    }

    private static func keyword(_ p: IRProperty) -> String { ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)) }
}
