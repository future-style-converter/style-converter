//
//  GridStretchWidth.swift
//  StyleEngine/layout/grid — wave 59 (lane L8, U5).
//
//  The inline half of grid stretch. css-grid-1 §6.2 and css-align-3 §6.1: an item
//  with `width: auto` under `justify-self: normal | stretch` is as wide as its grid
//  area. The renderer gave an item the HEIGHT of its px rows only, so an item
//  without content was as wide as its borders and padding; in a right-to-left grid
//  that box hugged the right edge and its left border was hidden under its own
//  content (css-grid/abspos/descendant-static-position-002 and -004). Compose
//  draws those two pages right; an empty bordered item can still be as narrow as
//  its borders there.
//
//  The width is known before layout only for px columns, and the plan covers empty
//  items only: one with content is measured by CSSGridLayout as before.
//

import CoreGraphics

enum GridStretchWidth {

    /// The border-box width of the area each of `children` fills, by index.
    /// - cells: the area of each child, from the renderer's own placement pass.
    static func plan(children: [IRComponent], cells: [GridCell], parent: LayoutAggregate,
                     columnGap: CGFloat) -> [Int: CGFloat] {
        guard let tracks = parent.gridTemplateColumns?.tracks, cells.count == children.count else { return [:] }
        var widths: [Int: CGFloat] = [:]
        for (i, child) in children.enumerated() where fills(child, parent: parent) {
            let columns = cells[i].col..<(cells[i].col + cells[i].colSpan)
            let sizes = columns.map { c -> CGFloat? in
                guard c < tracks.count, case .fixed(let px) = tracks[c].kind else { return nil }
                return px
            }
            guard !sizes.contains(where: { $0 == nil }) else { continue }
            // The gutters between the covered columns belong to the area (css-grid-1 §11.1).
            let area = sizes.compactMap { $0 }.reduce(0, +) + columnGap * CGFloat(columns.count - 1)
            let margins = FlexOuterFacts.margins(child.properties)
            widths[i] = max(0, area - margins.left - margins.right)
        }
        return widths
    }

    /// A box with an automatic width, stretched on the inline axis, without content in flow.
    private static func fills(_ child: IRComponent, parent: LayoutAggregate) -> Bool {
        let claim = ItemPlacementExtractor.extract(from: child.properties)
        var align = claim.grid.justifySelf
        if align == nil || align == .auto { align = parent.justifyItems }
        let stretched = align == nil || align == .stretch || align == .normal
        let empty = (child.text ?? "").isEmpty && child.pseudos == nil
            && (child.children ?? []).allSatisfy(ComponentRenderer.isOutOfFlow)
        let tag = child.meta?.sourceTag
        // An `auto` margin takes the space instead, a ratio or a vertical line has another width.
        let otherWidth = child.properties.contains { ["AspectRatio", "WritingMode"].contains($0.type) }
        return stretched && empty && !claim.explicitWidth && !otherWidth
            && !FlexAutoMargins.sides(child.properties).any && (tag == nil || tag == "div")
    }
}
