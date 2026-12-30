//
//  TablePartLimits.swift
//  StyleEngine/table — wave 61.
//
//  CSS 2.1 §10.7 leaves `min-height` and `max-height` of cells, rows and row groups undefined, and Chrome gives
//  them no effect: `td { height: 500px; min-height: 700px }` is 500px high. `min-width` of a cell counts.
//
//  A cell that floats, is absolutely positioned or is a flex or grid item is no part of a table but a block
//  (css-display-3 §2.7): its limits count like those of any block.
//
//  In a vertical table the block axis is another one: it keeps what it has.
//
//  Twin: TablePartLimits.kt on Compose.
//

import Foundation

enum TablePartLimits {

    private static let limits: Set<String> = ["MinHeight", "MaxHeight", "MinBlockSize", "MaxBlockSize"]

    static func applied(_ root: IRComponent) -> IRComponent { applied(root, inTable: true) }

    /// - Parameter inTable: false for the children of a flex or grid box.
    private static func applied(_ box: IRComponent, inTable: Bool) -> IRComponent {
        // Set on the table or above it, the mode is that of all its parts.
        if let mode = word(box, "WritingMode"), mode != "HORIZONTAL_TB" { return box }
        var out = box
        switch TableBoxTree.roleOf(box.properties, sourceTag: box.meta?.sourceTag) {
        case .cell, .row, .rowGroup:
            if !inTable || isTakenOut(box) {
                // The readers behind this one look at `display`: a float to the right stood beside the one to the left.
                let block = IRProperty(type: "Display", data: .string("BLOCK"))
                out = box.withProperties(box.properties.filter { $0.type != "Display" } + [block])
            } else if box.properties.contains(where: { limits.contains($0.type) }) {
                out = box.withProperties(box.properties.filter { !limits.contains($0.type) })
            }
        default: break
        }
        guard let children = out.children else { return out }
        let laysOut = !items.contains(word(box, "Display") ?? "")
        return out.withChildren(children.map { applied($0, inTable: laysOut) })
    }

    private static let items: Set<String> = ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"]

    private static func isTakenOut(_ box: IRComponent) -> Bool {
        ["ABSOLUTE", "FIXED"].contains(word(box, "Position") ?? "") || (word(box, "Float") ?? "NONE") != "NONE"
    }

    private static func word(_ box: IRComponent, _ type: String) -> String? {
        guard let data = box.properties.last(where: { $0.type == type })?.data else { return nil }
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(data))
    }
}
