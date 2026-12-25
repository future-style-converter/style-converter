//
//  VerticalFlowSides.swift
//  StyleEngine/typography/writing — wave 57 (lane L6): where the two flow axes
//  of a VERTICAL box start, as physical sides. One table for every layout that
//  has to turn its axes (flex: VerticalFlexAxes, tables: VerticalTableFlow).
//
//  Compose twin: typography/text/VerticalFlowSides.kt.
//

import Foundation

/// The start sides of a vertical box (css-writing-modes-4 §6.3, table).
struct VerticalFlowSides: Equatable {
    /// Blocks (rows, flex lines) run from the right: `-rl` modes.
    let blockStartRight: Bool
    /// Text runs from the bottom: rtl, or ltr in `sideways-lr`.
    let inlineStartBottom: Bool
    /// The used `direction`, which mirrors a horizontal layout's row.
    let rtl: Bool

    /// The sides for the used `properties`, or nil in a horizontal mode.
    static func of(_ properties: [IRProperty]) -> VerticalFlowSides? {
        guard let config = WritingModeExtractor.extract(from: properties), config.isVertical else { return nil }
        let direction = properties.last { $0.type == "Direction" }
            .flatMap { ValueExtractors.extractKeyword($0.data) }
        let rtl = direction?.uppercased() == "RTL"
        // `sideways-lr` turns its lines counter-clockwise: ltr runs upwards.
        let upwards = config.mode == .sidewaysLr
        let fromRight = config.mode == .verticalRl || config.mode == .sidewaysRl
        return VerticalFlowSides(blockStartRight: fromRight, inlineStartBottom: rtl != upwards, rtl: rtl)
    }
}
