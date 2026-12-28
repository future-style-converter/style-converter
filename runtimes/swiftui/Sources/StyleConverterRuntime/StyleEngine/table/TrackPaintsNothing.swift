//
//  TrackPaintsNothing.swift
//  StyleEngine/table — wave 60 (a-row-with-a-pointer-loses-its-cells).
//
//  The slot table has cells but no boxes for rows, groups and columns, so it refuses a
//  table when one of them declares something that would be lost. `tr { cursor: pointer }`
//  loses nothing. Neither do a counter (its number is in the text already), a rule for
//  pages, or a transition, which only says how a later change looks.
//
//  Twin: TableSpanGrid.paintsNothing on Compose, same list.
//

import Foundation

enum TrackPaintsNothing {

    private static let types: Set<String> = [
        "Cursor", "CounterReset", "CounterIncrement", "CounterSet", "UserSelect", "PointerEvents", "TouchAction", "WillChange",
        "BreakInside", "BreakBefore", "BreakAfter", "PageBreakInside", "PageBreakBefore", "PageBreakAfter",
    ]

    /// Does `p`, on the row, group or column `box`, neither paint nor move anything?
    static func holds(_ p: IRProperty, on box: IRComponent) -> Bool {
        if types.contains(p.type) || p.type.hasPrefix("Transition") || InertInitialValue.holds(p) { return true }
        switch p.type {
        case "Opacity": return (p.data["alpha"] ?? p.data).doubleValue == 1
        // Without a side to move to, `relative` is only the anchor of a placed child (CSS 2.1 §10.1).
        case "Position": return keyword(p) == "RELATIVE" && !LineFold.hasInset(box) && !holdsPlaced(box)
        default: return false
        }
    }

    private static func holdsPlaced(_ box: IRComponent) -> Bool {
        (box.children ?? []).contains { ComponentRenderer.isOutOfFlow($0) || holdsPlaced($0) }
    }

    private static func keyword(_ p: IRProperty) -> String { ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)) }
}
