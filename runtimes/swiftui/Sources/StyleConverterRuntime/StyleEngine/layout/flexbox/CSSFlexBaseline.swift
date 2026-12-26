//
//  CSSFlexBaseline.swift
//  StyleEngine/layout/flexbox — wave 58 (lane L26): baseline alignment of the
//  items of a flex row.
//
//  css-flexbox-1 §8.3: the items that say `baseline` are moved down until their
//  first baselines meet; the item with the largest distance from its top to its
//  baseline stays at the line's start. CSSFlexLayout put all of them at the
//  start: in css-multicol/baseline-004 the "SS" of the second item starts 2em
//  lower than the "PA" beside it, which must come down to it.
//

import SwiftUI

enum CSSFlexBaseline {

    /// How far each item moves down from the line's start; 0 for the items that
    /// are not aligned by their baseline (nil).
    static func shifts(_ baselines: [CGFloat?]) -> [CGFloat] {
        let lowest = baselines.compactMap { $0 }.max() ?? 0
        return baselines.map { $0.map { lowest - $0 } ?? 0 }
    }

    /// The cross size of a line that holds the moved items (§9.4 step 8).
    static func lineCross(_ cross: [CGFloat], shifts: [CGFloat]) -> CGFloat {
        zip(cross, shifts).map { $0 + $1 }.max() ?? 0
    }

    /// An item's own first baseline when it takes part. An item without text
    /// answers its bottom edge, the baseline §8.5 makes up for it.
    @available(iOS 16.0, *)
    static func baseline(of item: LayoutSubview, align: AlignmentKeyword, axis: ContainerAxis,
                         proposal: ProposedViewSize) -> CGFloat? {
        // In a column the baselines run along the main axis: §8.3 falls back to start.
        guard align == .baseline, axis == .horizontal else { return nil }
        return item.dimensions(in: proposal)[VerticalAlignment.firstTextBaseline]
    }
}
