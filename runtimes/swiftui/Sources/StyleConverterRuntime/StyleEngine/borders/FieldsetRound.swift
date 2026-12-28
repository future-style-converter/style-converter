//
//  FieldsetRound.swift
//  StyleEngine/borders — wave 60: a fieldset with round corners keeps the gap of its legend.
//
//  FieldsetFrame paints three straight pieces of border around the legend; with a
//  `border-radius` the fieldset was drawn as a plain box and the legend stood below the
//  line. Here the whole round border is painted once and the stretch behind the legend
//  is taken out of it. Twin of Compose borders/FieldsetRound.kt.
//

import SwiftUI

enum FieldsetRound {

    static func isRound(_ props: [IRProperty]) -> Bool { props.contains { $0.type.hasSuffix("Radius") } }

    /// Radii in px are drawn; one in per cent keeps the plain box.
    static func isDrawable(_ p: IRProperty) -> Bool { ValueExtractors.extractPx(p.data) != nil }
}

/// The whole border without the stretch behind the legend.
struct FieldsetRoundBorder<Legend: View>: View {
    let style: ComponentStyle
    let metrics: FieldsetFrameMetrics
    /// The space between the side borders, which the legend may take.
    let inner: CGFloat
    /// Only measured, never seen.
    let legend: Legend

    var body: some View {
        Color.clear
            .engineBorderSides(style.borderSides ?? AllBordersConfig(), radius: style.borderRadius,
                               currentColor: style.text.color ?? .black)
            .mask {
                FieldsetGapLayout(metrics: metrics, inner: inner) {
                    legend.hidden()
                    Color.black
                    Color.black
                    Color.black
                }
            }
    }
}

/// Subviews: the legend (for its size), and what stays of the border: left of it, right of it, below it.
/// The bounds are the border box, which starts half the legend's height below the frame.
struct FieldsetGapLayout: Layout {
    let metrics: FieldsetFrameMetrics
    let inner: CGFloat

    static func rects(in size: CGSize, legend: CGSize, metrics: FieldsetFrameMetrics) -> [CGRect] {
        let row = CGFloat(metrics.rowHeight(Double(legend.height)) - metrics.borderTop(Double(legend.height)))
        let inner = Double(size.width) - metrics.left - metrics.right
        let from = CGFloat(metrics.legendLeft(Double(legend.width), inner: inner)), to = from + legend.width
        return [CGRect(x: 0, y: 0, width: from, height: row),
                CGRect(x: to, y: 0, width: max(0, size.width - to), height: row),
                CGRect(x: 0, y: row, width: size.width, height: max(0, size.height - row))]
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        proposal.replacingUnspecifiedDimensions()
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let legend = subviews[0].sizeThatFits(ProposedViewSize(width: inner, height: nil))
        subviews[0].place(at: bounds.origin, proposal: ProposedViewSize(legend))
        for (view, rect) in zip(subviews.dropFirst(), Self.rects(in: bounds.size, legend: legend, metrics: metrics)) {
            view.place(at: CGPoint(x: bounds.minX + rect.minX, y: bounds.minY + rect.minY), proposal: ProposedViewSize(rect.size))
        }
    }
}
