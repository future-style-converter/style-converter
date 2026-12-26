//
//  VerticalRotatedRunLayout.swift
//  StyleConverterRuntime/Renderer — wave 56 (lane L16, U5b): a vertical line
//  of SIDEWAYS glyphs.
//
//  Latin text in a vertical writing mode lies on its side
//  (css-writing-modes-4 §5.1). iOS had no path for it: the run was painted
//  horizontally, so css-text-decor/line-through-vertical read "ABC ABC" across
//  the page where Chrome draws it down the page. The label is laid out as a
//  horizontal one — line boxes, decoration bands and all — against the box's
//  HEIGHT, and then turned a quarter; the box it reports is the turned one.
//
//  Compose twin: core/renderer/VerticalRunIntrinsics.kt
//  `rotatedRunMeasurePolicy`, which has drawn these runs since wave 5.
//

import SwiftUI

/// The quarter turn of one run and the length its lines wrap at.
struct VerticalRotatedRun: Equatable {
    /// +90 reads downwards, −90 upwards.
    let degrees: Double
    /// The available inline size, which is the box's height, or nil.
    let budgetPx: CGFloat?
    /// Wave 57 (L5 U3): the run stands at the right edge of its box.
    var atRight = false

    /// The turn for this run, or nil when it stays as it is.
    ///
    /// - Parameters:
    ///   - properties: the MERGED list; `writing-mode` is inherited.
    ///   - budgetPx: `VerticalUprightGate.budgetPx`, the §7.3.1 available
    ///     inline size the upright runs wrap at too. It is nil outside a WPT
    ///     capture, and so is the turn: the committed dark-stage pictures of
    ///     these properties were taken without it.
    static func of(properties: [IRProperty], text: String?, budgetPx: CGFloat?) -> VerticalRotatedRun? {
        guard let text, !text.isEmpty, let budgetPx,
              let mode = WritingModeExtractor.extract(from: properties)?.mode else { return nil }
        // nil = horizontal; upright runs have their own layout. A run that
        // mixes both classes is turned as a whole, like on Compose.
        guard let glyphs = VerticalTextFlow.runOrientation(
            writingMode: mode,
            textOrientation: TextOrientationExtractor.extract(from: properties)?.value ?? .mixed,
            text: text), glyphs != .upright else { return nil }
        // Only `sideways-lr` reads bottom to top (css-writing-modes-4 §3.1).
        return VerticalRotatedRun(degrees: mode == .sidewaysLr ? -90 : 90, budgetPx: budgetPx,
                                  atRight: VerticalRunEdge.standsAtRight(mode: mode, properties: properties))
    }
}

/// Measures its one subview with the axes swapped and centres it in the
/// swapped frame, so a quarter turn about the centre fills that frame exactly.
struct VerticalRotatedRunLayout: Layout {
    /// The available inline size — see `VerticalRotatedRun.budgetPx`.
    let budgetPx: CGFloat?

    /// The label's proposal: its WIDTH is the box's height. The statically
    /// known budget wins over the live proposal, because a VStack proposes a
    /// share of the remaining height that is no CSS length.
    private func swapped(_ proposal: ProposedViewSize) -> ProposedViewSize {
        let live = proposal.height.flatMap { $0.isFinite ? $0 : nil }
        return ProposedViewSize(width: budgetPx ?? live, height: nil)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        // The turned footprint: the label's height becomes the width.
        let size = subviews.first?.sizeThatFits(swapped(proposal)) ?? .zero
        return CGSize(width: size.height, height: size.width)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        // Centre on centre: `rotationEffect` turns about the label's centre.
        subviews.first?.place(at: CGPoint(x: bounds.midX, y: bounds.midY),
                              anchor: .center, proposal: swapped(proposal))
    }
}

/// Applies the turn, or nothing.
struct VerticalRotatedRunModifier: ViewModifier {
    /// nil keeps the label exactly as it was.
    let run: VerticalRotatedRun?
    /// The ambient direction, handed back to the label.
    @Environment(\.layoutDirection) private var direction

    func body(content: Content) -> some View {
        if let run {
            VerticalRotatedRunLayout(budgetPx: run.budgetPx) {
                content
                    // The label keeps its own direction, so an rtl line still
                    // starts at its right end …
                    .environment(\.layoutDirection, direction)
                    .rotationEffect(.degrees(run.degrees))
            }
            // Wave 57 (L5 U3): the first line of an `*-rl` run is at the right.
            .modifier(VerticalRunEdgeModifier(atRight: run.atRight))
            // … but the turn is physical: `direction` does not change which
            // way sideways glyphs face (css-writing-modes-4 §5.1), and SwiftUI
            // mirrors a rotation under rtl, which stood the line on its head.
            .environment(\.layoutDirection, .leftToRight)
        } else {
            content
        }
    }
}
