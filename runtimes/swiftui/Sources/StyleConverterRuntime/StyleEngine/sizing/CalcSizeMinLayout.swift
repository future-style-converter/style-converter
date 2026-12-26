//
//  CalcSizeMinLayout.swift
//  StyleEngine/sizing — wave 58 lane L27.
//
//  `min-width` / `min-height: calc-size(…)` (css-values-5 §11). The minimum
//  depends on the size of the content, so it needs a layout: measure the
//  content, compute the floor, take the larger of floor and preferred size. A
//  container that is too small is overflowed (css-sizing-3 §5.2). WPT css-values/
//  calc-size/calc-size-flex-001..009 and calc-size-aspect-ratio-003..005.
//  The arithmetic is CalcSizeValue.usedAsMinimum. Twin: CalcSizeMinLayout.kt.
//

import SwiftUI

struct CalcSizeMinLayout: Layout {
    /// True = `min-width`, false = `min-height`.
    let isWidth: Bool
    let value: CalcSizeValue
    /// The definite preferred size of this axis (declared, or from the ratio),
    /// which SizeApplier then does not frame itself. nil = `auto`.
    let specified: CGFloat?
    /// `specified` was computed from `aspect-ratio`.
    let fromRatio: Bool
    /// Padding and borders that a content-box size does not include.
    let inflation: CGFloat

    private func extent(_ sub: LayoutSubview, _ along: CGFloat?, _ proposal: ProposedViewSize) -> CGFloat {
        let size = sub.sizeThatFits(proposed(along, proposal))
        return isWidth ? size.width : size.height
    }

    private func proposed(_ along: CGFloat?, _ proposal: ProposedViewSize) -> ProposedViewSize {
        isWidth ? ProposedViewSize(width: along, height: proposal.height)
            : ProposedViewSize(width: proposal.width, height: along)
    }

    private func used(_ sub: LayoutSubview, _ proposal: ProposedViewSize) -> CGFloat {
        let available = isWidth ? proposal.width : proposal.height
        // 1px, not 0: at 0 a SwiftUI text drops its glyphs (MinContentWidthLayout).
        // The content height at a given width is one number: ask with no height.
        let maxContent = extent(sub, nil, proposal)
        let minContent = isWidth ? extent(sub, 1, proposal) : maxContent
        let natural = extent(sub, available, proposal)
        let content = value.usedAsMinimum(
            specified: specified, fromRatio: fromRatio,
            natural: max(0, natural - inflation),
            min: max(0, minContent - inflation), max: max(0, maxContent - inflation),
            available: available.map { max(0, $0 - inflation) })
        return content + inflation
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let sub = subviews.first else { return .zero }
        let along = used(sub, proposal)
        let size = sub.sizeThatFits(proposed(along, proposal))
        return isWidth ? CGSize(width: along, height: size.height)
            : CGSize(width: size.width, height: along)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let sub = subviews.first else { return }
        // The box has the size reported above; the content starts at its corner.
        sub.place(at: bounds.origin, anchor: .topLeading,
                  proposal: ProposedViewSize(bounds.size))
    }
}

/// `width: fit-content` as the clamp it is (css-sizing-3 §5.1): the max-content
/// size, but no more than the available width, but no less than the min-content
/// size. `.fixedSize`, which SizeApplier uses, is the max-content size alone;
/// that is wrong only where the space is smaller, and a box whose content has a
/// calc-size() width shows it (calc-size-min-max-sizes-001 and -003).
struct FitContentWidthLayout: Layout {
    private func width(_ sub: LayoutSubview, _ proposal: ProposedViewSize) -> CGFloat {
        let fit = CalcSizeValue(basis: .fitContent, factor: 1, offsetPx: 0)
        let probe = { (w: CGFloat?) in
            sub.sizeThatFits(ProposedViewSize(width: w, height: proposal.height)).width
        }
        return fit.preferredBasis(min: probe(1), max: probe(nil), available: proposal.width)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let sub = subviews.first else { return .zero }
        let w = width(sub, proposal)
        let h = sub.sizeThatFits(ProposedViewSize(width: w, height: proposal.height)).height
        return CGSize(width: w, height: h)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, anchor: .topLeading,
                              proposal: ProposedViewSize(bounds.size))
    }
}
