//
//  ColumnGrounds.swift
//  StyleEngine/table — wave 60 (the ground of a column is not drawn, a column group breaks the columns).
//
//  `<col style="background: …">` (CSS 2.1 §17.5.1): a column is painted under its rows and cells and only where the
//  cells are. So its colour is the ground of every cell of the column that has none of its own and stands in a row and
//  a group without one. The slot table (TableSpanGrid) knows no painted columns: such a table fell back to rows that
//  do not share columns.
//
//  A `<colgroup>` draws nothing itself (§17.3). Where it says no border it gives way to its `<col>` boxes, and columns
//  that say nothing at all are left out: they stood beside the rows as boxes of their own.
//
//  Limit: a picture as the ground of a column runs over the whole column; it is left out, with a line in the log.
//
//  Twin: table/ColumnGrounds.kt on Compose.
//

import Foundation

enum ColumnGrounds {

    static func applied(_ root: IRComponent) -> IRComponent {
        guard let children = root.children, !isVertical(root) else { return root }
        let out = root.withChildren(children.map(applied))
        guard role(out) == .table, children.contains(where: isColumn) else { return out }
        return plain(onCells(out))
    }

    /// Vertical tables draw their columns by themselves (VerticalTableGrid).
    private static func isVertical(_ c: IRComponent) -> Bool {
        let mode = ValueExtractors.normalize(ValueExtractors.extractKeyword(c.properties.last { $0.type == "WritingMode" }?.data))
        return mode.hasPrefix("VERTICAL") || mode.hasPrefix("SIDEWAYS")
    }

    private static let colour = "BackgroundColor"

    private static func isGround(_ p: IRProperty) -> Bool {
        (p.type == colour || p.type == "BackgroundImage") && !InertInitialValue.holds(p)
    }

    private static func paints(_ c: IRComponent) -> Bool { c.properties.contains(where: isGround) }

    /// A column box of the HTML parser; a declared `display: table-column` has its own path.
    private static func isColumn(_ c: IRComponent) -> Bool {
        TableBoxTree.generatesNoBoxes(c.meta?.sourceTag) && !c.properties.contains { $0.type == "Display" }
    }

    private static func role(_ c: IRComponent) -> TableBoxTree.Role { TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag) }

    private static func ground(_ c: IRComponent) -> IRProperty? { c.properties.last { $0.type == colour && isGround($0) } }

    /// Every column with the group it is in, in order; an empty group is one column.
    private static func chains(_ table: IRComponent) -> [[IRComponent]] { TableBoxTree.columnChains(table.children) }

    // MARK: - The colours

    static func onCells(_ table: IRComponent) -> IRComponent {
        let columns = chains(table)
        guard columns.contains(where: { $0.contains(where: paints) }) else { return table }
        if columns.contains(where: { $0.contains { $0.properties.contains { $0.type == "BackgroundImage" && isGround($0) } } }) {
            _ = PropertyTracker.logOnce(key: "column-ground:\(table.id)", message: "a picture on a table column is not drawn")
        }
        let colours: [IRProperty?] = columns.map { chain in chain.lazy.compactMap(ground).first }
        let children = (table.children ?? []).map { part -> IRComponent in
            if isColumn(part) { return bare(part) }
            if paints(part) { return part }
            switch role(part) {
            case .row: return rows([part], colours)[0]
            case .rowGroup: return part.withChildren(rows(part.children ?? [], colours))
            default: return part
            }
        }
        return table.withChildren(children)
    }

    private static func bare(_ c: IRComponent) -> IRComponent {
        let out = c.withProperties(c.properties.filter { !isGround($0) })
        return out.children.map { kids in out.withChildren(kids.map(bare)) } ?? out
    }

    /// The rows of one group; a cell with `rowspan` keeps its slots taken in the rows below (HTML §4.9.12).
    private static func rows(_ rows: [IRComponent], _ colours: [IRProperty?]) -> [IRComponent] {
        var taken = Set<TableSpanGrid.Slot>()
        return rows.enumerated().map { r, row in
            guard role(row) == .row, let cells = row.children else { return row }
            var at = 0
            let painted = paints(row)
            return row.withChildren(cells.map { cell in
                guard role(cell) == .cell else { return cell }
                while taken.contains(.init(row: r, col: at)) { at += 1 }
                let wide = span(cell.meta?.attrs?.colspan), high = span(cell.meta?.attrs?.rowspan)
                for y in (r + 1)..<max(r + 1, min(r + high, rows.count)) {
                    for x in at..<(at + wide) { taken.insert(.init(row: y, col: x)) }
                }
                // A cell over several columns shows them all; the first one stands for them.
                let given = at < colours.count ? colours[at] : nil
                at += wide
                guard let given, !painted, !paints(cell) else { return cell }
                return cell.withProperties(cell.properties.filter { $0.type != colour } + [given])
            })
        }
    }

    private static func span(_ text: String?) -> Int {
        let n = text.flatMap { Int($0.trimmingCharacters(in: .whitespaces)) } ?? 1
        return min(max(n, 1), 1000)
    }

    // MARK: - The boxes

    /// The table without column boxes that say nothing, or with `<col>` boxes in place of a plain group.
    static func plain(_ table: IRComponent) -> IRComponent {
        let parts = table.children ?? []
        let boxes = parts.filter(isColumn)
        guard !boxes.isEmpty, boxes.allSatisfy({ saysOnly($0, sizes) && ($0.children ?? []).allSatisfy { saysOnly($0, sizes) } }) else { return table }
        let silent = boxes.allSatisfy { saysOnly($0, []) && ($0.children ?? []).allSatisfy { saysOnly($0, []) } }
        return table.withChildren(parts.flatMap { part -> [IRComponent] in
            guard isColumn(part) else { return [part] }
            if silent { return [] }
            guard let cols = part.children, !cols.isEmpty else { return [part] }
            // The width of the group is the one of its columns without a width (HTML §4.9.3).
            let given = part.properties.filter { sizes.contains($0.type) }
            return cols.map { col in
                saysOnly(col, []) ? col.withProperties(col.properties + given) : col
            }
        })
    }

    private static let sizes: Set<String> = ["Width"]

    /// Nothing a table would show or count, besides `types`.
    private static func saysOnly(_ c: IRComponent, _ types: Set<String>) -> Bool {
        c.meta?.attrs?.colspan == nil && (c.selectors ?? []).isEmpty && (c.media ?? []).isEmpty && c.properties.allSatisfy { p in
            types.contains(p.type) || InertInitialValue.isBoxSizing(p) || InertInitialValue.holds(p)
                || p.type.hasPrefix("Margin") || p.type.hasPrefix("Padding") || InheritedText.inheritedTypes.contains(p.type)
        }
    }
}
