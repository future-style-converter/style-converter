//
//  CollapsedTableGeometry.swift
//  Wave 56 (lane L14, U2) — the geometry of `border-collapse: collapse`
//  (CSS 2.1 §17.6.2) that the table tracks did not model. Three facts:
//
//  1. Neighbouring cells SHARE one border. Each cell carries its whole border
//     on the wire, so a grid line was drawn twice: border-collapse-empty-cell
//     had 20 px lines where Chrome has 10. Moving every following track back
//     by one border width lays the two copies on top of each other.
//  2. A table column box is never drawn as a box (§17.2, css-tables-3 §2.1).
//     A post-load capture bakes `display: table-column` and a size onto <col>,
//     and that size pushed the grid 63 px down (border-collapse-dynamic-col-001).
//  3. The table's own border lies half inside its width: the table box is the
//     width plus HALF of each border (border-collapse-dynamic-oof: 50 px wide,
//     50 px borders, 100 px outside).
//
//  Conflict resolution between DIFFERENT borders (§17.6.2.1) is not modelled:
//  the overlap is only used where every cell has the same border, because there
//  the painting order cannot show. Twin of the Compose CollapsedTableGeometry.kt.
//

import Foundation

enum CollapsedTableGeometry {

    /// The four physical sides, as the wire names them.
    private static let sides = ["Top", "Right", "Bottom", "Left"]

    /// Border styles that draw nothing, whatever the width says.
    private static let unpainted: Set<String> = ["", "NONE", "HIDDEN"]

    /// One painted border: what two neighbours must agree on to be one line.
    private struct Edge: Equatable {
        let px: Double          // the used width
        let style: String       // the painted style keyword
        let color: IRValue?     // the wire's colour value, compared as written
    }

    /// The value of `type` (last one wins, as in the cascade).
    private static func value(_ props: [IRProperty], _ type: String) -> IRValue? {
        props.last(where: { $0.type == type })?.data
    }

    /// An enum value in the wire's upper-case, underscore spelling ("" = absent).
    private static func keyword(_ props: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(value(props, type)))
    }

    /// A definite pixel length, or nil (absent, %, auto …).
    private static func px(_ props: [IRProperty], _ type: String) -> Double? {
        ValueExtractors.extractPx(value(props, type)).map(Double.init)
    }

    /// The border on `side`, or nil when that side draws nothing.
    private static func edge(_ props: [IRProperty], _ side: String) -> Edge? {
        let style = keyword(props, "Border\(side)Style")
        guard !unpainted.contains(style),                                        // initial style: none
              let width = px(props, "Border\(side)Width"), width > 0 else { return nil }  // unknown: never guess
        return Edge(px: width, style: style, color: value(props, "Border\(side)Color"))
    }

    /// Does this box draw a border on any side?
    private static func hasBorder(_ props: [IRProperty]) -> Bool {
        sides.contains { edge(props, $0) != nil }
    }

    /// Is this a table (declared, or an HTML <table>) in the collapsing model?
    private static func collapses(_ props: [IRProperty], sourceTag: String?) -> Bool {
        // The collapse test first: it is false for nearly every box asked.
        keyword(props, "BorderCollapse") == "COLLAPSE"
            && TableBoxTree.roleOf(props, sourceTag: sourceTag) == .table
    }

    /// The role of a child: declared display first, HTML tag second.
    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    /// How far the following tracks move back onto the previous border, per
    /// axis; nil when the cells do not all share one border.
    ///
    /// Vertically the answer is 0 when the rows declare a height: this runtime
    /// honours a row's own height, and in the collapsing model that height
    /// already IS the distance between two grid lines. (Compose never reads a
    /// row's height, so its twin has one number for both axes.)
    static func overlap(properties: [IRProperty], sourceTag: String?,
                        children: [IRComponent]?) -> TableSeparatedTracks.Spacing? {
        guard collapses(properties, sourceTag: sourceTag), !hasBorder(properties) else { return nil }
        // The rows, with row groups spliced away and column boxes left out.
        let rows = (children ?? [])
            .filter { !isDeclaredColumn($0) && !TableBoxTree.generatesNoBoxes($0.meta?.sourceTag) }
            .flatMap { role($0) == .rowGroup ? ($0.children ?? []) : [$0] }
        guard !rows.contains(where: { hasBorder($0.properties) }) else { return nil }  // a §17.6.2.1 conflict
        let cells = rows.flatMap { $0.children ?? [] }
        guard cells.count >= 2, cells.allSatisfy({ role($0) == .cell }),               // one cell shares with nobody
              let first = edge(cells[0].properties, "Top"),                            // the border all must have
              cells.allSatisfy({ c in sides.allSatisfy { edge(c.properties, $0) == first } })
        else { return nil }
        let rowsDeclareHeight = rows.contains { px($0.properties, "Height") != nil }
        return .init(horizontalPx: -first.px, verticalPx: rowsDeclareHeight ? 0 : -first.px)
    }

    /// A box that DECLARES `display: table-column` / `-group`: fact 2 above.
    static func isDeclaredColumn(_ c: IRComponent) -> Bool {
        ["TABLE_COLUMN", "TABLE_COLUMN_GROUP"].contains(keyword(c.properties, "Display"))
    }

    /// Fact 3: a collapsing table with its own border and a definite
    /// content-box size, rewritten to the border-box size CSS gives it. Every
    /// other component comes back unchanged.
    static func withHalvedOwnBorder(_ c: IRComponent) -> IRComponent {
        let p = c.properties
        guard collapses(p, sourceTag: c.meta?.sourceTag),
              keyword(p, "BoxSizing") == "CONTENT_BOX", hasBorder(p),
              let width = px(p, "Width"), let height = px(p, "Height") else { return c }  // auto: content decides
        let b = { (side: String) in edge(p, side)?.px ?? 0 }                     // 0 for an unpainted side
        let replaced: [String: IRValue] = [
            "Width": length(width + (b("Left") + b("Right")) / 2),
            "Height": length(height + (b("Top") + b("Bottom")) / 2),
            "BoxSizing": .string("BORDER_BOX"),                                  // the sums above are outer sizes
        ]
        return IRComponent(id: c.id, name: c.name,
                           properties: p.map { IRProperty(type: $0.type, data: replaced[$0.type] ?? $0.data) },
                           selectors: c.selectors, media: c.media, children: c.children, slot: c.slot,
                           text: c.text, pseudos: c.pseudos, meta: c.meta, variables: c.variables)
    }

    /// One pixel length in the converter's own shape.
    private static func length(_ px: Double) -> IRValue {
        .object(["type": .string("length"), "px": .double(px)])
    }

    /// The in-flow children `parent` really lays out: facts 2 and 3 applied.
    static func childBoxes(of parent: IRComponent, _ flow: [IRComponent]) -> [IRComponent] {
        let boxes = role(parent) == .table ? flow.filter { !isDeclaredColumn($0) } : flow
        return boxes.map(withHalvedOwnBorder)
    }
}
