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
//  Wave 60 (grid-items-not-stretched): and so is an item WITH content, where the grid
//  knows its own width: the columns are then solved here (px, %, fr, minmax, and the
//  content columns from the measured items), by the same GridTrackMath the layout uses.
//  Without that width only px columns are known, and only empty items take part.
//

import CoreGraphics

enum GridStretchWidth {

    /// The border-box width of the area each of `children` fills, by index.
    /// - cells: the area of each child, from the renderer's own placement pass.
    /// - contentWidth: the grid's own content width, where it is known.
    /// - extent: the one-line outer width of a child, nil when it cannot be told.
    static func plan(children: [IRComponent], cells: [GridCell], parent: LayoutAggregate,
                     columnGap: CGFloat, contentWidth: CGFloat? = nil,
                     extent: (IRComponent) -> CGFloat? = { _ in nil }, least: (IRComponent) -> CGFloat? = { _ in nil }) -> [Int: CGFloat] {
        if let contentWidth, let columns = solved(children: children, cells: cells, parent: parent, columnGap: columnGap,
                                                  contentWidth: contentWidth, extent: extent, least: least) {
            var widths: [Int: CGFloat] = [:]
            for (i, child) in children.enumerated() where takesItsWidth(child) {
                guard let area = area(of: cells[i], columns: columns, gap: columnGap) else { continue }
                let room = max(0, area - margins(child, in: area))
                // Wave 64, css-grid-1 §6.2: one that is placed in its area and not stretched is as wide as its content, and a
                // text that breaks its lines there as wide as the area (`place-items: center` around a sentence).
                if fillsItsArea(child, parent: parent) || (extent(child) ?? 0) > area + 0.5 { widths[i] = room }
            }
            return widths
        }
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

    /// The width of the grid area of each child with a share of it: the area is its containing
    /// block (css-grid-1 §9). `img { width: 100% }` was as wide as the whole grid.
    static func areas(children: [IRComponent], cells: [GridCell], parent: LayoutAggregate, columnGap: CGFloat,
                      contentWidth: CGFloat?, extent: (IRComponent) -> CGFloat?, least: (IRComponent) -> CGFloat? = { _ in nil }) -> [Int: CGFloat] {
        guard let contentWidth, children.contains(where: countsFromArea),
              let columns = solved(children: children, cells: cells, parent: parent,
                                   columnGap: columnGap, contentWidth: contentWidth, extent: extent, least: least) else { return [:] }
        var out: [Int: CGFloat] = [:]
        for (i, child) in children.enumerated() where countsFromArea(child) {
            out[i] = area(of: cells[i], columns: columns, gap: columnGap)
        }
        return out
    }

    /// A size, padding or margin with a percentage: alone (a bare number on the wire of the last two), or, since wave 61,
    /// in an expression. What a `var()` holds is not known here. Compose: GridCellBlock.
    private static func countsFromArea(_ child: IRComponent) -> Bool {
        child.properties.contains { p in
            if let text = p.data["expr"]?.stringValue { return isAcross(p.type) && (text.contains("%") || text.contains("var(")) }
            if sizes.contains(p.type) { return p.data["type"]?.stringValue == "percentage" }
            return isAcross(p.type) && (p.data.doubleValue ?? 0) != 0
        }
    }

    private static let sizes: Set<String> = ["Width", "MaxWidth", "MinWidth", "InlineSize", "MaxInlineSize", "MinInlineSize"]

    /// Paddings and margins of all four sides count from the width (CSS 2.1 §8.3, §8.4).
    private static func isAcross(_ type: String) -> Bool {
        sizes.contains(type) || type.hasPrefix("Padding") || type.hasPrefix("Margin")
    }

    /// The left and right margin of `child` together, its shares of `area` counted (a bare number is a percentage).
    private static func margins(_ child: IRComponent, in area: CGFloat) -> CGFloat {
        let plain = FlexOuterFacts.margins(child.properties)
        func side(_ type: String, _ px: CGFloat) -> CGFloat {
            guard let data = child.properties.last(where: { $0.type == type })?.data else { return px }
            if let share = data.doubleValue { return area * CGFloat(share) / 100 }
            if let text = data["expr"]?.stringValue { return LengthShare.px(text, of: area) ?? px }
            return px
        }
        return side("MarginLeft", plain.left) + side("MarginRight", plain.right)
    }

    /// The covered columns and the gutters between them (css-grid-1 §11.1).
    private static func area(of cell: GridCell, columns: [CGFloat], gap: CGFloat) -> CGFloat? {
        guard cell.col < columns.count, cell.colSpan > 0 else { return nil }
        let covered = cell.col..<min(cell.col + cell.colSpan, columns.count)
        return columns[covered].reduce(0, +) + gap * CGFloat(covered.count - 1)
    }

    /// The width of every column, or nil when one hangs on an item nobody can measure here.
    private static func solved(children: [IRComponent], cells: [GridCell], parent: LayoutAggregate, columnGap: CGFloat,
                               contentWidth: CGFloat, extent: (IRComponent) -> CGFloat?, least: (IRComponent) -> CGFloat?) -> [CGFloat]? {
        guard let tracks = parent.gridTemplateColumns?.tracks.map(\.kind), !tracks.isEmpty,
              cells.count == children.count, contentWidth > 0 else { return nil }
        var content = [CGFloat](repeating: 0, count: tracks.count), words = content
        for (i, track) in tracks.enumerated() {
            switch track {
            case .fixed, .percent, .flexible, .minmax, .floored, .share: continue
            case .adaptive: return nil                      // GridRepeatCount wrote out the ones it knows
            case .automatic, .content:
                for (n, cell) in cells.enumerated() where cell.col == i && cell.colSpan == 1 {
                    guard let width = extent(children[n]) else { return nil }
                    content[i] = max(content[i], width)
                    words[i] = max(words[i], least(children[n]) ?? 0)
                }
            }
        }
        return GridTrackMath.columnWidths(tracks: tracks, containerWidth: contentWidth, columnGap: columnGap,
                                          maxContent: content, stretches: FlexWrapPlan.alignContentStretches(parent.justifyContent), least: words)
    }

    /// A box with an automatic width, stretched on the inline axis, without content in flow.
    private static func fills(_ child: IRComponent, parent: LayoutAggregate) -> Bool {
        let empty = (child.text ?? "").isEmpty && child.pseudos == nil
            && (child.children ?? []).allSatisfy(ComponentRenderer.isOutOfFlow)
        let tag = child.meta?.sourceTag
        return empty && (tag == nil || tag == "div") && stretches(child, parent: parent)
    }

    /// A box with an automatic width under `justify-self: normal | stretch`, replaced ones not (css-align-3 §6.1).
    private static func stretches(_ child: IRComponent, parent: LayoutAggregate) -> Bool {
        fillsItsArea(child, parent: parent) && takesItsWidth(child)
    }

    private static func fillsItsArea(_ child: IRComponent, parent: LayoutAggregate) -> Bool {
        var align = ItemPlacementExtractor.extract(from: child.properties).grid.justifySelf
        if align == nil || align == .auto { align = parent.justifyItems }
        return align == nil || align == .stretch || align == .normal
    }

    /// A box whose width the grid may give it.
    private static func takesItsWidth(_ child: IRComponent) -> Bool {
        let claim = ItemPlacementExtractor.extract(from: child.properties)
        // An `auto` margin takes the space instead, a vertical line has another width. A box with a
        // ratio is as wide as its area too and takes its height from that (wave 60, css-grid-1 §6.2).
        let ratio = child.properties.contains { $0.type == "AspectRatio" } && (claim.explicitHeight || !(child.children?.isEmpty == false))
        let otherWidth = ratio || child.properties.contains { $0.type == "WritingMode" }
        return !claim.explicitWidth && !otherWidth && !ComponentRenderer.isInlineAtom(child)
            && !ReplacedImageContent.isCandidate(child) && !FlexAutoMargins.sides(child.properties).any
    }
}
