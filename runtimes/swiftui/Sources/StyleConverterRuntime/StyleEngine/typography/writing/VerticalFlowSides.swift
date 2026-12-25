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
    /// Text runs from the bottom: rtl, or ltr in `sideways-lr`. Goes by the
    /// USED direction, which `text-orientation: upright` sets to ltr.
    let inlineStartBottom: Bool
    /// The COMPUTED `direction`: SwiftUI mirrors a horizontal layout's row by
    /// it, whatever the text orientation.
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
        // css-writing-modes-4 §5.1: `upright` "causes the used value of
        // direction to be ltr" in the vertical-* modes; sideways-* ignore it.
        let orientation = TextOrientationExtractor.extract(from: properties)?.value ?? .mixed
        // The `ch` rule asks the same question: do the letters stand upright?
        let forcedLtr = VerticalInlineAxis.chAdvanceIsVertical(writingMode: config.mode,
                                                               textOrientation: orientation)
        let usedRtl = rtl && !forcedLtr
        return VerticalFlowSides(blockStartRight: fromRight, inlineStartBottom: usedRtl != upwards, rtl: rtl)
    }
}
