//
//  MulticolSliceWindows.swift
//  StyleEngine/columns — wave 56 lane L17 (U1-ios-slices).
//
//  The view half of MulticolSlicePlan: one clipped window per band, each
//  holding a full clone of the container's content, shifted so that its own
//  band shows. Same construction as MulticolFloatStripSliceLayout (wave 48).
//

// SwiftUI for the Layout protocol and the window chain.
import SwiftUI

/// The sliced content of a multicol container.
@available(iOS 16.0, *)
struct MulticolSliceWindows<Content: View>: View {
    /// Where the bands are and where they show.
    let plan: MulticolSlicePlan
    /// The container's content width (the box the windows sit in).
    let containerWidthPx: Double
    /// The container's ordinary content pass, cloned once per window.
    @ViewBuilder let content: () -> Content

    var body: some View {
        // Every window starts at the container's content origin and is moved
        // to its column by a paint offset, so windows never push each other.
        ZStack(alignment: .topLeading) {
            // The list is fixed for one document, so the index is a stable id.
            ForEach(Array(plan.windows.enumerated()), id: \.offset) { _, window in
                MulticolStripLayout(offsetsPx: plan.offsetsPx,
                                    // The plan speaks container coordinates;
                                    // the strip lives inside the window.
                                    shiftPx: Double(window.translate.height - window.clipRect.minY),
                                    widthPx: Double(window.clipRect.width),
                                    itemWidthsPx: plan.itemWidthsPx, stacks: plan.stacks) { content() }
                    // The window is the column box …
                    .frame(width: window.clipRect.width, height: window.clipRect.height,
                           alignment: .topLeading)
                    // … and only this band of the strip shows through it.
                    // Hard edges, like `.clipped()`: a fractional column width
                    // must not blend a column's last pixel with its neighbour.
                    .clipShape(ColumnWindowClip(overhangPx: CGFloat(plan.inlineOverhangPx), beforePx: CGFloat(plan.startOverhangPx)),
                               style: FillStyle(antialiased: false))
                    // To its column (and, below a spanner, down to its row).
                    .offset(x: window.clipRect.minX, y: window.clipRect.minY)
            }
        }
        // The container's own size: the windows may overflow it sideways
        // (css-overflow-3 §2), they never change it.
        .frame(width: CGFloat(containerWidthPx), height: CGFloat(plan.blockSizePx),
               alignment: .topLeading)
    }
}

/// The column box, longer at its inline end by `overhangPx`: content wider than
/// its column shows up to the middle of the gap. 0 is the plain box clip.
@available(iOS 16.0, *)
struct ColumnWindowClip: Shape {
    /// The extra width in px.
    let overhangPx: CGFloat
    /// And before its start, for the marks of a list (css-lists-3 §3.5: outside of the item's box).
    var beforePx: CGFloat = 0

    func path(in rect: CGRect) -> Path {
        Path(CGRect(x: rect.minX - beforePx, y: rect.minY, width: rect.width + beforePx + overhangPx, height: rect.height))
    }
}

/// Places every child of one clone at its strip offset plus the window shift.
@available(iOS 16.0, *)
struct MulticolStripLayout: Layout {
    /// The plan's strip offsets, in child order.
    let offsetsPx: [Double]
    /// The window's shift: strip band start to window top (usually < 0).
    let shiftPx: Double
    /// The width the children are offered: the window's own width.
    let widthPx: Double
    /// One width per child instead, or nil (MulticolSlicePlan.itemWidthsPx).
    var itemWidthsPx: [Double]? = nil
    /// The children stand flush, as they measure.
    var stacks = false

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        // The window's frame decides the size; nothing here may widen it.
        CGSize(width: widthPx, height: 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        // One offset per child, or the plan describes a different child list
        // than the one composed: say so and stack, never guess.
        let aligned = subviews.count == offsetsPx.count
        if !aligned, !stacks {
            PropertyTracker.logOnce(
                key: "multicol-slice-windows-mismatch",
                message: "multicol slice windows: \(offsetsPx.count) offsets for "
                    + "\(subviews.count) subviews — children flush-stacked")
        }
        // The column width with an open height, as every multicol pass measures.
        let column = ProposedViewSize(width: CGFloat(widthPx), height: nil)
        var stackedPx = 0.0
        for (index, sub) in subviews.enumerated() {
            // Its own offer when the plan names one per child.
            let own = aligned ? itemWidthsPx?[index] : nil
            let offer = own.map { ProposedViewSize(width: CGFloat($0), height: nil) } ?? column
            // The strip position of this child, moved by the window shift.
            let y = (aligned ? offsetsPx[index] : stackedPx) + shiftPx
            sub.place(at: CGPoint(x: bounds.minX, y: bounds.minY + CGFloat(y)),
                      anchor: .topLeading, proposal: offer)
            // Only flush children need the real heights.
            if !aligned { stackedPx += Double(sub.sizeThatFits(offer).height) }
        }
    }
}
