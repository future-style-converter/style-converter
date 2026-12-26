//
//  BlockFillMargins.swift
//  Wave 57 (lane L11, U4) — the horizontal margins of an auto-width block.
//
//  CSS 2.1 §10.3.3: margins + borders + padding + width together equal the
//  width of the containing block. The composed-capture fill (ComponentRenderer,
//  the `wptBlockFlowFillWidth` fold) took off only the borders and the padding,
//  so selectors/has-style-sharing-001's bars, with 1em margins, ran 32 px past
//  their right edge. The Compose twin gets this from its margin-then-fill
//  modifier order and needs no arithmetic.
//

import CoreGraphics

enum BlockFillMargins {

    /// The border-box width left for an auto-width block inside a containing
    /// block of `containingWidth`: that width less the used left and right
    /// margins. Never negative.
    static func borderBoxWidth(containingWidth: CGFloat, margin: MarginConfig?,
                               context: SpacingContext) -> CGFloat {
        // No margin declared: the frozen value, untouched.
        guard let margin else { return containingWidth }
        let left = usedPx(margin.left, containingWidth: containingWidth, context: context)
        let right = usedPx(margin.right, containingWidth: containingWidth, context: context)
        // A negative margin widens the box (§10.3.3 has no lower bound on it);
        // margins wider than the container leave no width at all.
        return max(0, containingWidth - left - right)
    }

    /// One margin's used value in the auto-width case.
    private static func usedPx(_ v: LengthValue, containingWidth: CGFloat,
                               context: SpacingContext) -> CGFloat {
        // The SAME resolver MarginApplier spends the margin with, so the width
        // and the drawn margin cannot disagree.
        switch SpacingResolver.resolve(v, ctx: context, isPadding: false) {
        case .px(let px):
            return px
        case .percent(let fraction):
            return fraction * containingWidth       // §8.3: of the containing block's width
        case .auto:
            return 0                                // §10.3.3: width auto turns auto margins into 0
        case .skip:
            return 0                                // unresolvable: MarginApplier draws it as 0 too
        }
    }
}
