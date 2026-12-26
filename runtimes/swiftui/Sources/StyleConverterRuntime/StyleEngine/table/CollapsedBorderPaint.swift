//
//  CollapsedBorderPaint.swift
//  StyleEngine/table — wave 58 (lane L26): when a cell's collapsed border lies
//  over the cell's content.
//
//  Collapsed borders belong to the TABLE and are painted at the end of its
//  background phase: after the backgrounds of every block in the cells, before
//  floats and text. css-tables/collapsed-border-paint-phase-002 has a red block
//  that must vanish under the border; -001 a green inline-block that must cover it.
//  Every other border lies under all of its box's content
//  (StyleBuilder.borderBehindContent).
//

import Foundation

enum CollapsedBorderPaint {

    /// True when a block with a background of its own is in the flow of this
    /// collapsed-border cell. Blocks AND inline boxes over one border cannot both
    /// be right with a border drawn once; the block wins then, as before wave 58.
    static func staysOnTop(_ cell: IRComponent, effective: [IRProperty]) -> Bool {
        guard TableBoxTree.roleOf(cell.properties, sourceTag: cell.meta?.sourceTag) == .cell,
              let collapse = effective.last(where: { $0.type == "BorderCollapse" })?.data,
              ValueExtractors.extractKeyword(collapse)?.uppercased() == "COLLAPSE" else { return false }
        return holdsPaintedBlock(cell)
    }

    /// Looks through unpainted blocks; what lies in a float, an inline or a
    /// positioned box is painted later, with that box.
    private static func holdsPaintedBlock(_ parent: IRComponent) -> Bool {
        (parent.children ?? []).contains { child in
            guard isInFlowBlock(child) else { return false }
            let painted = child.properties.contains { $0.type == "BackgroundColor" || $0.type == "BackgroundImage" }
            return painted || holdsPaintedBlock(child)
        }
    }

    private static func isInFlowBlock(_ box: IRComponent) -> Bool {
        if (LayoutExtractor.extract(from: box.properties)?.position ?? .staticPos) != .staticPos { return false }
        if InlineTagShrinkToFit.isInlineLevel(box) { return false }
        func keyword(_ type: String) -> String {
            let data = box.properties.last { $0.type == type }?.data
            return data.flatMap { ValueExtractors.extractKeyword($0) }?.uppercased() ?? ""
        }
        return !keyword("Display").hasPrefix("INLINE") && ["", "NONE"].contains(keyword("Float"))
    }
}
