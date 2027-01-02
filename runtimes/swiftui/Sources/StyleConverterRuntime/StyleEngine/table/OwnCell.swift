//
//  OwnCell.swift
//  StyleEngine/table — wave 64
//
//  `display: table` is an old way to make a box as wide as its content
//  (`body { display: table; margin: auto }`), and what stands in such a box are
//  ordinary boxes. CSS 2.1 §17.2.1 rule 2 puts each run of them into one
//  anonymous cell, and the cells into one anonymous row. Without it they stood
//  below each other, each a row of its own. Twin: OwnCell.kt.
//

import Foundation

enum OwnCell {
    /// `table` with the cells and rows its own boxes lack, and no margins on its cells, or `table` itself.
    static func applied(_ table: IRComponent) -> IRComponent {
        guard role(table) == .table else { return table }
        let whole = withCells(table)
        return marginless(whole) ?? whole
    }

    /// CSS 2.1 §8.3: margins do not apply to a cell. `margin-top: -15px` moved one over the text above the table. nil: nothing to do.
    private static func marginless(_ box: IRComponent) -> IRComponent? {
        var changed = false
        let children = (box.children ?? []).map { child -> IRComponent in
            switch role(child) {
            case .cell where !isLoose(child) && child.properties.contains { TableBodyForest.marginTypes.contains($0.type) }:
                changed = true
                return child.withProperties(child.properties.filter { !TableBodyForest.marginTypes.contains($0.type) })
            case .row, .rowGroup:
                guard let bare = marginless(child) else { return child }
                changed = true
                return bare
            default: return child
            }
        }
        return changed ? box.withChildren(children) : nil
    }

    /// Its own text stays with it: that is a cell already.
    private static func withCells(_ table: IRComponent) -> IRComponent {
        guard TableBoxTree.roleOf(table.properties) == .table, (table.text ?? "").allSatisfy(\.isWhitespace),
              // An HTML <table> cannot hold them: the parser moves them out.
              table.meta?.sourceTag?.lowercased() != "table" else { return table }
        let children = table.children ?? []
        guard children.contains(where: isOrdinary) else { return table }

        var out: [IRComponent] = []
        var row: [IRComponent] = []
        var cell: [IRComponent] = []
        func closeCell() {
            if !cell.isEmpty { row.append(made(table, "#cell\(out.count)-\(row.count)", "TABLE_CELL", cell)) }
            cell.removeAll()
        }
        func closeRow() {
            closeCell()
            if !row.isEmpty { out.append(made(table, "#row\(out.count)", "TABLE_ROW", row)) }
            row.removeAll()
        }
        for child in children {
            if isLoose(child) || isBoxless(child) {
                out.append(child)
            } else if isOrdinary(child) {
                cell.append(spaceless(child))
            } else if role(child) == .cell {
                closeCell()
                row.append(child)
            } else {
                closeRow()
                out.append(child)
            }
        }
        closeRow()
        return table.withChildren(out)
    }

    /// The children of `table` as the document has them: through the row and the cell made here.
    static func written(_ table: IRComponent) -> [IRComponent] {
        (table.children ?? []).flatMap { child -> [IRComponent] in
            let display = AbsposRatioShrinkToFit.keyword(child.properties, "Display")
            guard child.isMade, display == "TABLE_ROW" || display == "TABLE_CELL" else { return [child] }
            return written(child)
        }
    }

    private static let boxless: Set<String> = ["NONE", "TABLE_COLUMN", "TABLE_COLUMN_GROUP"]
    private static let columnTags: Set<String> = ["col", "colgroup"]

    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    private static func isOrdinary(_ c: IRComponent) -> Bool {
        if isLoose(c) || isBoxless(c) || AbsposRatioShrinkToFit.keyword(c.properties, "Display") == "CONTENTS" { return false }
        let own = role(c)
        return own == .none || own == .table
    }

    /// Nothing of it is drawn, so the boxes before and after it share a cell: a hidden menu between two paragraphs.
    private static func isBoxless(_ c: IRComponent) -> Bool {
        boxless.contains(AbsposRatioShrinkToFit.keyword(c.properties, "Display") ?? "")
            || columnTags.contains(c.meta?.sourceTag?.lowercased() ?? "")
    }

    /// Out of flow: such a box is in no cell.
    private static func isLoose(_ c: IRComponent) -> Bool {
        ["ABSOLUTE", "FIXED"].contains(AbsposRatioShrinkToFit.keyword(c.properties, "Position"))
    }

    /// A browser drops the blanks between the boxes of a table before it makes the cell.
    private static func spaceless(_ c: IRComponent) -> IRComponent {
        c.meta?.role == "ws-after" ? c.withMeta { $0.role = nil } : c
    }

    private static func made(_ table: IRComponent, _ suffix: String, _ display: String, _ kids: [IRComponent]) -> IRComponent {
        IRComponent(id: table.id + suffix, name: table.name + suffix,
                    properties: [IRProperty(type: "Display", data: .string(display))],
                    selectors: nil, media: nil, children: kids, slot: nil, text: nil, pseudos: nil, meta: nil).made
    }
}
