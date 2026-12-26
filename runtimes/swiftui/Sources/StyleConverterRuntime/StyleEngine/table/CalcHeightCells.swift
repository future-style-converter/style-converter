//
//  CalcHeightCells.swift
//  Wave 57 (lane L10, U6) — a table whose cells all declare `height: calc(<n>px)`
//  and hold one line of text (css-values/calc-height-table-1). Three rules of
//  CSS 2.1 were missing on it:
//
//   1. §17.5.3: the height of a row or row group is a MINIMUM. The row group's
//      own 500 px cut a two-row table to one row on iOS.
//   2. §17.5.2.2: a column of an auto-width table is as wide as its content. On
//      Android the first cell took the whole row and the second was lost; the
//      iOS tracks already do this.
//   3. HTML's UA sheet gives cells `vertical-align: middle`: the text stands in
//      the middle of its 500 px, not at the top.
//
//  Rule 3 is written as the box css-tables-3 describes in other words: the
//  cell's text moves into one anonymous flex box of the cell's height that
//  centres it (ChildlessFlexText already draws that on both runtimes).
//
//  Wave 58 (lane L7, U8) adds a fourth, for the width: see ColumnText. iOS only:
//  the same box around the Compose Text did not change its table (still 2 px too wide).
//
//  SCOPE. Only an UNBAKED calc() height: a cell whose px height was read back
//  from the page is as high as its line in every passing table, so the three
//  rules would change nothing there but the rounding. Capture-gated by the
//  caller. Twin of the Compose CalcHeightCells.kt.
//

import SwiftUI

enum CalcHeightCells {

    /// The suffix of the generated box.
    private static let suffix = "#middle"

    /// Is `name` the name of the generated box?
    static func isGenerated(_ name: String) -> Bool { name.hasSuffix(suffix) }

    /// The whole px of a column that holds `advance` px of text.
    static func columnWidth(_ advance: CGFloat) -> CGFloat { advance.rounded() }

    /// Wave 58 (lane L7, U8) — a Text is rounded UP to whole px, so two columns of
    /// 26.2 px of text made the table 2 px too wide. This reports the nearest px, where
    /// Blink's own edges land. Nil (every other text): the view itself.
    struct ColumnText: ViewModifier {
        let advance: CGFloat?

        func body(content: Content) -> some View {
            if let advance {
                OneLine(width: CalcHeightCells.columnWidth(advance)) { content }
            } else {
                content
            }
        }
    }

    /// One text on one line, in a box of `width` px or of its own width when that is less.
    private struct OneLine: Layout {
        let width: CGFloat

        func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
            guard let line = subviews.first?.sizeThatFits(.unspecified) else { return .zero }
            return CGSize(width: min(line.width, width), height: line.height)
        }

        func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
            subviews.first?.place(at: bounds.origin, anchor: .topLeading, proposal: .unspecified)
        }
    }

    /// Declarations that pick another width or another place for the text.
    private static let bails: Set<String> = ["Width", "MinWidth", "MaxWidth", "VerticalAlign",
                                             "TableLayout", "WritingMode", "BoxSizing"]

    /// Declared display first, HTML tag second: the reading of the whole table path.
    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    /// Does `c` declare anything the rule does not cover?
    private static func isPlaced(_ c: IRComponent) -> Bool {
        c.properties.contains { bails.contains($0.type) }
    }

    /// The px of a `calc(<n>px)` Height, or nil for every other height.
    private static func calcPx(_ c: IRComponent) -> Double? {
        guard let expr = c.properties.last(where: { $0.type == "Height" })?.data["expr"]?.stringValue
        else { return nil }
        let word = expr.filter { !$0.isWhitespace }                              // one length: spaces carry nothing
        guard word.hasPrefix("calc("), word.hasSuffix("px)") else { return nil }
        return Double(String(word.dropFirst("calc(".count).dropLast("px)".count)))  // a sum is no number: nil
    }

    /// Is `cell` one line of text under a calc() height, with nothing that places it?
    private static func isPlainCell(_ cell: IRComponent) -> Bool {
        role(cell) == .cell && ["td", "th"].contains(cell.meta?.sourceTag) && calcPx(cell) != nil
            && !(cell.text ?? "").allSatisfy(\.isWhitespace) && (cell.children ?? []).isEmpty
            && (cell.meta?.runs ?? []).isEmpty && cell.pseudos == nil && !isPlaced(cell)
    }

    /// Does the rule hold for all of `table`? One foreign cell and the table keeps its layout.
    static func applies(_ table: IRComponent) -> Bool {
        guard role(table) == .table, let kids = table.children, !kids.isEmpty else { return false }
        let rows = kids.flatMap { role($0) == .rowGroup ? ($0.children ?? []) : [$0] }
        let cells = rows.flatMap { $0.children ?? [] }
        guard rows.allSatisfy({ role($0) == .row }), !cells.isEmpty,
              cells.allSatisfy(isPlainCell) else { return false }
        // The collapsing model shares borders; a declared size or alignment above the cells wins over the rule.
        let collapse = ValueExtractors.normalize(ValueExtractors.extractKeyword(
            table.properties.last(where: { $0.type == "BorderCollapse" })?.data))
        return collapse != "COLLAPSE" && !isPlaced(table) && !kids.contains(where: isPlaced)
            && !rows.contains(where: isPlaced)
    }

    /// The in-flow children `parent` really lays out: the rules applied, or the list as it is.
    static func childBoxes(of parent: IRComponent, _ flow: [IRComponent]) -> [IRComponent] {
        applies(parent) ? flow.map(rewritten) : flow
    }

    /// group → row → cell; a group or row loses the height its cells already exceed (rule 1).
    private static func rewritten(_ c: IRComponent) -> IRComponent {
        guard role(c) != .cell else { return withMiddleText(c) }
        return c.withProperties(c.properties.filter { $0.type != "Height" })
            .withChildren(c.children?.map(rewritten))
    }

    /// Rule 3: the text in a centring box of the cell's height; the cell wraps that box.
    private static func withMiddleText(_ cell: IRComponent) -> IRComponent {
        guard let px = calcPx(cell) else { return cell }                         // proven by `applies`
        let height: IRValue = .object(["type": .string("length"), "px": .double(px)])
        let box = IRComponent(
            id: cell.id + suffix, name: cell.name + suffix,
            properties: [IRProperty(type: "Display", data: .string("FLEX")),
                         IRProperty(type: "AlignItems", data: .string("CENTER")),
                         IRProperty(type: "Height", data: height)],
            selectors: nil, media: nil, children: nil, slot: nil,
            text: cell.text, pseudos: nil, meta: TextRanges.taken(from: cell))
        return IRComponent(id: cell.id, name: cell.name,
                           properties: cell.properties.filter { $0.type != "Height" },
                           selectors: cell.selectors, media: cell.media, children: [box], slot: cell.slot,
                           text: nil, pseudos: cell.pseudos, meta: cell.meta, variables: cell.variables)
    }
}
