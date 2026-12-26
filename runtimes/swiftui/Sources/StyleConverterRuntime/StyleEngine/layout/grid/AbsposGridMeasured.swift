//
//  AbsposGridMeasured.swift
//  Wave 58 (lane L30, backlog 58.26) — center / end alignment of an absolutely
//  positioned grid child whose size is known only once it is laid out.
//
//  AbsposGridStaticPosition.staticOffset runs before layout. A child without a
//  declared size (an `<img>`) could not be aligned there and stood at the
//  start of its area: in css-grid/abspos/grid-abspos-staticpos-align-self-
//  img-001 / -002 and -justify-self-img-001 all `center` and `end` pictures
//  were at the start. Compose measures the child first and never had this.
//
//  This layout has the size of its child and only moves it, by the part of the
//  alignment that needs that size; staticOffset keeps the rest.
//

import SwiftUI

/// The part of the static position that waits for the child's size.
struct AbsposGridMeasured: Equatable {
    /// One physical axis, in the terms of `AbsposGridStaticPosition.shift`.
    struct Axis: Equatable {
        let axis: AbsposGridArea.Axis
        let mirrored: Bool
        let content: Double

        /// What is missing in the shift that was computed without the size.
        func extra(child: Double) -> Double {
            AbsposGridStaticPosition.shift(axis, child: child, mirrored: mirrored, content: content, padding: 0)
                - AbsposGridStaticPosition.shift(axis, child: nil, mirrored: mirrored, content: content, padding: 0)
        }
    }

    var x: Axis?
    var y: Axis?

    /// nil when staticOffset's own answer stands on both axes.
    static func plan(parentStyle: ComponentStyle, containerProperties: [IRProperty],
                     childProperties: [IRProperty], hasItems: Bool = true) -> AbsposGridMeasured? {
        guard parentStyle.layout7?.display == .grid else { return nil }
        let grid = AbsposGridStaticPosition.areaPlan(parentStyle: parentStyle, containerProperties: containerProperties,
                                                     childProperties: childProperties, hasItems: hasItems)
        let size = SizeExtractor.extract(from: childProperties)
        func axis(_ axis: AbsposGridArea.Axis, _ declared: LengthValue?, vertical: Bool) -> Axis? {
            // A percentage or keyword size is resolved elsewhere; only `auto` is measured.
            guard declared == nil || declared == LengthValue.auto, !axis.insetOwned,
                  let content = AbsposGridStaticPosition.contentExtent(parentStyle, vertical: vertical) else { return nil }
            let measured = Axis(axis: axis, mirrored: !vertical && AbsposGridStaticPosition.isMirrored(containerProperties),
                                content: Double(content))
            // At the start edge no size is needed.
            return axis.factor == 0 && axis.reversed == measured.mirrored ? nil : measured
        }
        let plan = AbsposGridMeasured(x: axis(grid.x, size.width, vertical: false),
                                      y: axis(grid.y, size.height, vertical: true))
        return plan.x == nil && plan.y == nil ? nil : plan
    }
}

/// Moves the one child by `plan`; the reported size stays the child's.
struct AbsposGridMeasuredLayout: Layout {
    let plan: AbsposGridMeasured

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        subviews.first?.sizeThatFits(proposal) ?? .zero
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        guard let child = subviews.first else { return }
        let size = child.sizeThatFits(proposal)
        let dx = plan.x?.extra(child: Double(size.width)) ?? 0
        let dy = plan.y?.extra(child: Double(size.height)) ?? 0
        child.place(at: CGPoint(x: bounds.minX + CGFloat(dx), y: bounds.minY + CGFloat(dy)),
                    anchor: .topLeading, proposal: proposal)
    }
}

/// Applies the plan; identity when there is none.
struct AbsposGridMeasuredAlign: ViewModifier {
    let plan: AbsposGridMeasured?

    @ViewBuilder
    func body(content: Content) -> some View {
        if let plan { AbsposGridMeasuredLayout(plan: plan) { content } } else { content }
    }
}
