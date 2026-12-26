//
//  VerticalTableFlow.swift
//  StyleEngine/table — wave 57 (lane L6, U4): a table in a VERTICAL writing
//  mode.
//
//  css-tables-3 §2.1 / css-writing-modes-4 §6: rows follow the table's BLOCK
//  axis and cells its INLINE axis. In a vertical mode the rows therefore stand
//  side by side and the cells of a row run down (or up). css-tables/
//  baseline-vertical came out sideways, with every `<tr>` border drawn and
//  taking room that the separated model does not give it.
//
//  The mode is the TABLE's: `writing-mode` does not apply to rows
//  (css-writing-modes-4 §3.2), so the table publishes it to them.
//
//  Compose twin: table/VerticalTableFlow.kt. The placement itself is
//  Renderer/TableSeparatedLayout.swift with its axes exchanged.
//

import SwiftUI

/// What a vertical table tells its row groups and rows.
struct VerticalTableFlow: Equatable {
    /// Which physical side rows and cells start from.
    let sides: VerticalFlowSides
    /// `border-collapse: separate`: a row then has no border of its own.
    let separated: Bool

    /// The track plan of a vertical table box, one of its row groups (both run
    /// their children along the block axis) or a row (`isRow`, inline axis).
    /// CSS 2.1 §17.6.1's two lengths are logical, so `horizontalPx` separates
    /// cells and `verticalPx` rows; `band` frames the table box alone.
    func plan(isRow: Bool, spacing: TableSeparatedTracks.Spacing, band: Bool,
              publish: TableSeparatedTracks.Spacing?) -> ComponentRenderer.TableTrackPlan {
        let between = isRow ? spacing.horizontalPx : spacing.verticalPx
        // Shared borders overlap (negative) and have no frame.
        let bandAlongRows = band ? CGFloat(max(0, spacing.verticalPx)) : 0
        let bandAlongCells = band ? CGFloat(max(0, spacing.horizontalPx)) : 0
        return ComponentRenderer.TableTrackPlan(
            axis: isRow ? .vertical : .horizontal,
            spacing: CGFloat(between),
            bandWidth: bandAlongRows,
            bandHeight: bandAlongCells,
            publish: publish,
            fromRight: sides.blockStartRight,
            fromBottom: sides.inlineStartBottom)
    }

    /// `properties` of a row without the border and padding it does not have:
    /// no border in the separated model, and never a padding (CSS 2.1 §17.6.1,
    /// §8.4). Its background stays.
    func rowBox(_ properties: [IRProperty]) -> [IRProperty] {
        properties.filter {
            if $0.type.hasPrefix("Padding") { return false }
            return !(separated && $0.type.hasPrefix("Border") && Self.isEdge($0.type))
        }
    }

    /// A border edge longhand, as opposed to `border-spacing`/`-collapse`.
    private static func isEdge(_ type: String) -> Bool {
        type.hasSuffix("Width") || type.hasSuffix("Style") || type.hasSuffix("Color") || type.hasSuffix("Radius")
    }
}

/// The nearest enclosing table's vertical flow; nil in a horizontal table.
private struct VerticalTableFlowKey: EnvironmentKey {
    static let defaultValue: VerticalTableFlow? = nil
}

extension EnvironmentValues {
    /// Written by EVERY table box (value or nil), so an outer table's flow never
    /// reaches the rows of a table inside one of its cells.
    var verticalTableFlow: VerticalTableFlow? {
        get { self[VerticalTableFlowKey.self] }
        set { self[VerticalTableFlowKey.self] = newValue }
    }
}
