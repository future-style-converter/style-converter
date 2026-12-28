//
//  GridColumnFlow.swift
//  StyleEngine/layout/grid — wave 60, round 8.
//
//  `grid-auto-flow: column` with written rows (css-grid-1 §8.5): the items fill each column down to the last written
//  row, then begin the next. The placement is the one of `row` with the two axes exchanged. It is written into the
//  items as lines, so that everything that reads a grid sees the same places; the columns come from
//  GridImplicitColumns. A grid without rows is that file's own case.
//
//  Twin: GridColumnFlow.kt on Compose.
//

import Foundation

enum GridColumnFlow {

    static func applied(_ box: IRComponent) -> IRComponent {
        guard let kids = box.children else { return box }
        let inside = box.withChildren(kids.map(applied))
        return placed(inside) ?? inside
    }

    private static func placed(_ grid: IRComponent) -> IRComponent? {
        guard let flow = word(grid, "GridAutoFlow"), flow.hasPrefix("COLUMN"),
              ["GRID", "INLINE_GRID"].contains(word(grid, "Display") ?? ""), (grid.text ?? "").isEmpty, grid.pseudos == nil,
              let own = LayoutExtractor.extract(from: grid.properties), own.gridTemplateAreas == nil,
              let rows = own.gridTemplateRows?.tracks.count, rows > 0, let kids = grid.children else { return nil }
        let items = FlexboxApplier.sorted(kids.filter { !ComponentRenderer.isOutOfFlow($0) })
        let asked = items.map { ItemPlacementExtractor.extract(from: $0.properties).grid.request }
        // Names and lines from the end need the template's own reader.
        guard asked.allSatisfy(isPlain) else { return nil }
        let across = asked.map { r in
            var t = GridItemRequest()
            (t.colStart, t.colEnd, t.colSpan) = (r.rowStart, r.rowEnd, r.rowSpan)
            (t.rowStart, t.rowEnd, t.rowSpan) = (r.colStart, r.colEnd, r.colSpan)
            return t
        }
        let cells = GridPlacer.assign(across, columnCount: rows).cells
        var lines: [String: GridCell] = [:]
        for (item, cell) in zip(items, cells) { lines[item.id] = cell }
        let children = kids.map { kid -> IRComponent in
            guard let cell = lines[kid.id] else { return kid }
            let line = { (type: String, n: Int) in
                IRProperty(type: type, data: .object(["type": .string("number"), "number": .int(n)]))
            }
            return kid.withProperties(kid.properties.filter { !placing.contains($0.type) } + [
                line("GridColumnStart", cell.row + 1), line("GridColumnEnd", cell.row + 1 + cell.rowSpan),
                line("GridRowStart", cell.col + 1), line("GridRowEnd", cell.col + 1 + cell.colSpan),
            ])
        }
        return grid.withProperties(grid.properties.filter { $0.type != "GridAutoFlow" }).withChildren(children)
    }

    private static let placing: Set<String> = [
        "GridColumnStart", "GridColumnEnd", "GridRowStart", "GridRowEnd", "GridArea", "GridColumn", "GridRow",
    ]

    private static func isPlain(_ r: GridItemRequest) -> Bool {
        r.colStartName == nil && r.colEndName == nil && r.rowStartName == nil && r.rowEndName == nil
            && [r.colStart, r.colEnd, r.rowStart, r.rowEnd].allSatisfy { ($0 ?? 1) > 0 }
    }

    private static func word(_ box: IRComponent, _ type: String) -> String? {
        box.properties.last { $0.type == type }.flatMap { ValueExtractors.extractKeyword($0.data) }.map(ValueExtractors.normalize)
    }
}
