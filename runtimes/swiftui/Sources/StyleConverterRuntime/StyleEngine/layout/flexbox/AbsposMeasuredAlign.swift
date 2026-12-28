//
//  AbsposMeasuredAlign.swift
//  StyleEngine/layout/flexbox — wave 56 (lane L10, U2).
//
//  css-flexbox-1 §4.1: the static position of an absolutely positioned
//  child of a flex container is that of a sole flex item, so
//  `align-items: center` centres it. AbsposStaticOffset computes that shift
//  from the child's DECLARED extent; for an auto-height child there is none,
//  and it fell back to the start edge. On css-images/gradient/
//  gradient-powerless-hue-* (a text label in a 50 px `align-items: center`
//  row) every label sat at the top of its box instead of in the middle.
//
//  Here layout itself does the measuring: the child is taken at its natural
//  height and aligned inside a frame of the container's content height.
//
//  The horizontal twin (wave 60, AbsposMeasuredAcross) lays the child out at
//  shrink-to-fit width, which `.fixedSize` does not express (it would stop long
//  text from wrapping), and only moves it.
//

import SwiftUI

/// Where to align one child, and in what height.
struct AbsposMeasuredPlan: Equatable {
    /// The container's content-box height.
    let height: CGFloat
    /// True for the bottom edge, false for the centre.
    let toEnd: Bool
}

extension AbsposStaticPosition {

    /// The plan for one child, or nil when staticOffset's own answer stands:
    /// the child declares a height, an inset owns the axis, the container
    /// height is not definite, or the claim is a start / `safe` one (`safe`
    /// falls back on overflow, which needs the measured size).
    static func measuredVerticalPlan(containerProperties: [IRProperty],
                                     childProperties: [IRProperty],
                                     containerH: CGFloat?) -> AbsposMeasuredPlan? {
        guard let containerH, isAutoHeight(childProperties) else { return nil }
        // Same claim, same fallback to align-items, as staticOffset — so the
        // two can never disagree about which alignment applies.
        let pos = withAlignItemsFallback(
            resolveStatic(containerProperties: containerProperties,
                          childProperties: childProperties),
            containerProperties: containerProperties,
            childProperties: childProperties,
            alignItems: StyleBuilder.build(from: containerProperties).layout7?.alignItems)
        guard let spec = pos.y, !spec.safe else { return nil }
        switch spec.base {
        case .center:
            return AbsposMeasuredPlan(height: containerH, toEnd: false)
        case .start:
            // A reversed axis starts at the bottom edge.
            return spec.reversed ? AbsposMeasuredPlan(height: containerH, toEnd: true) : nil
        case .end:
            return spec.reversed ? nil : AbsposMeasuredPlan(height: containerH, toEnd: true)
        }
    }

    /// No height of any kind declared (`auto` counts as none). A percentage
    /// or keyword height is left alone: its used value comes from elsewhere.
    private static func isAutoHeight(_ properties: [IRProperty]) -> Bool {
        !properties.contains { p in
            (p.type == "Height" || p.type == "BlockSize")
                && ValueExtractors.extractKeyword(p.data)?.lowercased() != "auto"
        }
    }
}

/// Applies the plan; identity when there is none.
struct AbsposMeasuredAlign: ViewModifier {
    let plan: AbsposMeasuredPlan?

    @ViewBuilder
    func body(content: Content) -> some View {
        if let plan {
            content
                // Natural height. The child's own flexible frame
                // (PositionApplier, when an inset owns the other axis) hugs
                // under a nil height proposal, so this is the child's box.
                .fixedSize(horizontal: false, vertical: true)
                // An overflowing child stays aligned, i.e. overflows both
                // ways for center — the `unsafe` default of css-align-3 §4.4.
                .frame(height: plan.height, alignment: plan.toEnd ? .bottomLeading : .leading)
        } else {
            content
        }
    }
}

/// Wave 60 — the same across: where to align a child whose width is known once it is laid out.
struct AbsposAcrossPlan: Equatable {
    /// The container's content-box width.
    let width: CGFloat
    let spec: AbsposStaticPosition.AxisSpec
}

extension AbsposStaticPosition {

    /// The horizontal claim of a child without a width; nil when staticOffset's own answer stands.
    static func measuredHorizontalPlan(containerProperties: [IRProperty], childProperties: [IRProperty],
                                       containerW: CGFloat?) -> AbsposAcrossPlan? {
        let sized = childProperties.contains { p in
            (p.type == "Width" || p.type == "InlineSize") && ValueExtractors.extractKeyword(p.data)?.lowercased() != "auto"
        }
        guard let containerW, !sized, !hasNonAutoInset(childProperties, vertical: false) else { return nil }
        let pos = withAlignItemsFallback(
            resolveStatic(containerProperties: containerProperties, childProperties: childProperties),
            containerProperties: containerProperties, childProperties: childProperties,
            alignItems: StyleBuilder.build(from: containerProperties).layout7?.alignItems)
        guard let spec = pos.x, spec.base != .start || spec.reversed else { return nil }
        return AbsposAcrossPlan(width: containerW, spec: spec)
    }
}

/// Moves the one child by the free room its size leaves; the reported size stays the child's.
struct AbsposAcrossLayout: Layout {
    let plan: AbsposAcrossPlan

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        subviews.first?.sizeThatFits(proposal) ?? .zero
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let child = subviews.first else { return }
        let size = child.sizeThatFits(proposal)
        let dx = AbsposStaticPosition.axisOffset(childPx: Double(size.width), containerPx: Double(plan.width), spec: plan.spec)
        child.place(at: CGPoint(x: bounds.minX + CGFloat(dx), y: bounds.minY), anchor: .topLeading, proposal: proposal)
    }
}

/// Applies the plan; identity when there is none.
struct AbsposMeasuredAcross: ViewModifier {
    let plan: AbsposAcrossPlan?

    @ViewBuilder
    func body(content: Content) -> some View {
        if let plan { AbsposAcrossLayout(plan: plan) { content } } else { content }
    }
}
