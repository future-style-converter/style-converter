//
//  AnonymousTableFixup.swift
//  Wave 56 (lane L14, U3) — the anonymous table boxes of CSS 2.1 §17.2.1 /
//  css-tables-3 §2.2 around table parts that have no table.
//
//  `display: table-cell` boxes directly in a block or inline parent get an
//  anonymous row and table around them, so they sit side by side and size like
//  cells. Without it each part is laid out as a box of its own: the css-tables
//  fixup-dynamic-anonymous-* pages put two 100x50 row groups next to each other
//  (with a 4 px gap) and stacked two cells that belong side by side.
//
//  Only a parent whose WHOLE in-flow content is table parts is rewritten: a mix
//  of parts and ordinary boxes needs line layout around the anonymous table.
//  The synthetic boxes carry no meta (no tag, no role), like the ones of
//  TableBodyForest. Twin of the Compose AnonymousTableFixup.kt.
//

import Foundation

enum AnonymousTableFixup {

    /// Parents that are left alone although they are no table: flex and grid
    /// containers turn a table part into a block item (css-display-3 §2.7), and
    /// `contents` / `none` have no box to hold a table.
    private static let noFixup: Set<String> =
        ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID", "CONTENTS", "NONE"]

    /// A child's role by its DECLARED display only: an HTML parser never leaves
    /// a bare <td> without its table.
    private static func role(_ c: IRComponent) -> TableBoxTree.Role { TableBoxTree.roleOf(c.properties) }

    /// Is this a part that needs a table around it (a lone caption never occurs)?
    private static func isLoose(_ c: IRComponent) -> Bool {
        switch role(c) {
        case .rowGroup, .row, .cell: return true
        case .table, .caption, .none: return false
        }
    }

    /// One generated box named after its parent.
    private static func anonymous(_ parent: IRComponent, _ suffix: String, _ display: String,
                                  _ kids: [IRComponent]) -> IRComponent {
        IRComponent(id: parent.id + suffix, name: parent.name + suffix,
                    properties: [IRProperty(type: "Display", data: .string(display))],
                    selectors: nil, media: nil, children: kids, slot: nil,
                    text: nil, pseudos: nil, meta: nil).made                          // meta nil: no tag, no role
    }

    /// Every run of consecutive cells wrapped in one anonymous row (§17.2.1 rule 2).
    private static func rowsAround(_ parent: IRComponent, _ kids: [IRComponent]) -> [IRComponent] {
        var out: [IRComponent] = []                                              // the finished list, in order
        var run: [IRComponent] = []                                              // the open run of cells
        func close() {                                                           // ends the open run, if any
            guard !run.isEmpty else { return }
            out.append(anonymous(parent, "#row\(out.count)", "TABLE_ROW", run))
            run.removeAll()
        }
        for kid in kids {
            if role(kid) == .cell { run.append(kid) } else { close(); out.append(kid) }
        }
        close()                                                                  // the last run has no successor
        return out
    }

    /// `flow` (the in-flow children of `parent`) with loose table parts wrapped
    /// in one anonymous table, or `flow` itself.
    static func childBoxes(of parent: IRComponent, _ flow: [IRComponent]) -> [IRComponent] {
        guard flow.count >= 2, flow.allSatisfy(isLoose) else { return flow }     // the cheap test first
        // A table, row group or row is a proper parent of table parts; a cell is out of scope.
        guard TableBoxTree.roleOf(parent.properties, sourceTag: parent.meta?.sourceTag) == .none else { return flow }
        let display = ValueExtractors.normalize(ValueExtractors.extractKeyword(
            parent.properties.last(where: { $0.type == "Display" })?.data))
        guard !noFixup.contains(display) else { return flow }
        guard (parent.text ?? "").allSatisfy(\.isWhitespace) else { return flow }  // text beside parts: line layout
        // A row group may itself hold loose cells: they need a row too.
        let parts = flow.map { part in
            role(part) == .rowGroup ? part.withChildren(rowsAround(part, part.children ?? [])) : part
        }
        return [anonymous(parent, "#table", "TABLE", rowsAround(parent, parts))]
    }
}
