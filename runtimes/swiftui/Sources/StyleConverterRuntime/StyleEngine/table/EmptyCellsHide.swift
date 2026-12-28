//
//  EmptyCellsHide.swift
//  StyleEngine/table — wave 60, round 8.
//
//  `empty-cells: hide` (CSS 2.1 §17.6.1.1): with separated borders a cell without content paints neither its
//  background nor its borders; it keeps its place and its size. The property inherits from the table.
//
//  Twin: EmptyCellsHide.kt on Compose.
//

import Foundation

enum EmptyCellsHide {

    private static let painted: Set<String> = ["BackgroundColor", "BackgroundImage"]
    private static let colors = ["BorderTopColor", "BorderRightColor", "BorderBottomColor", "BorderLeftColor"]
    private static let clear: IRValue = .object(["srgb": .object(["r": .double(0), "g": .double(0), "b": .double(0), "a": .double(0)])])

    static func applied(_ root: IRComponent) -> IRComponent {
        guard declares(root) else { return root }
        return walk(root, hides: false, separate: true)
    }

    private static func declares(_ c: IRComponent) -> Bool {
        c.properties.contains { $0.type == "EmptyCells" } || (c.children ?? []).contains(where: declares)
    }

    private static func walk(_ c: IRComponent, hides: Bool, separate: Bool) -> IRComponent {
        let hides = word(c, "EmptyCells").map { $0 == "HIDE" } ?? hides
        let separate = word(c, "BorderCollapse").map { $0 != "COLLAPSE" } ?? separate
        if hides, separate, TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag) == .cell, isEmpty(c) {
            let kept = c.properties.filter { !painted.contains($0.type) && !colors.contains($0.type) }
            return c.withProperties(kept + colors.map { IRProperty(type: $0, data: clear) })
        }
        return c.withChildren(c.children.map { $0.map { walk($0, hides: hides, separate: separate) } })
    }

    /// Only space that collapses away is nothing (CSS 2.1 §17.6.1.1): a cell with a no-break space, U+00A0, is painted.
    private static let collapsing: Set<Unicode.Scalar> = [" ", "\t", "\n", "\r", "\u{0C}"]

    private static func isEmpty(_ c: IRComponent) -> Bool {
        (c.text ?? "").unicodeScalars.allSatisfy(collapsing.contains) && (c.children ?? []).isEmpty && c.pseudos == nil
    }

    private static func word(_ c: IRComponent, _ type: String) -> String? {
        c.properties.last { $0.type == type }.flatMap { ValueExtractors.extractKeyword($0.data) }.map(ValueExtractors.normalize)
    }
}
