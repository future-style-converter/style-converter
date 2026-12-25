//
//  FieldsetFrame.swift
//  StyleConverterRuntime — wave 57, lane L12 (U2).
//
//  Draws the frame FieldsetBox generates: the legend centred on the top
//  border, the border's bands around it with a gap where the legend is, and
//  the content below. Twin of Compose borders/FieldsetFrame.kt.
//

import SwiftUI

/// The frame's numbers, in px.
struct FieldsetFrameMetrics: Equatable {
    var top = 0.0                                                                // border widths
    var right = 0.0
    var bottom = 0.0
    var left = 0.0
    var padLeft = 0.0                                                            // the legend starts after it
    var marginLeft = 0.0                                                         // set for an auto-width fieldset only
    var marginRight = 0.0
    var height: Double?                                                          // border-box height, when declared

    init(_ props: [IRProperty]) {
        top = FieldsetValues.border(props, "Top")
        right = FieldsetValues.border(props, "Right")
        bottom = FieldsetValues.border(props, "Bottom")
        left = FieldsetValues.border(props, "Left")
        padLeft = FieldsetValues.padding(props, "Left")
        marginLeft = FieldsetValues.px(props, "MarginLeft") ?? 0
        marginRight = FieldsetValues.px(props, "MarginRight") ?? 0
        height = FieldsetValues.px(props, "Height")
    }

    /// The row the legend and the top border share.
    func rowHeight(_ legend: Double) -> Double { max(top, legend) }

    /// How far the top border moves down when the legend is taller than it.
    /// Whole px, as Chrome snaps border lines.
    func borderTop(_ legend: Double) -> Double { max(0, (legend - top) / 2).rounded() }

    /// How far a legend thinner than the border moves down.
    func legendTop(_ legend: Double) -> Double { max(0, (top - legend) / 2) }
}

struct FieldsetFrame: View {
    let component: IRComponent
    @Environment(\.wptBlockFlowFillWidth) private var fillWidth
    @Environment(\.containingBlockWidth) private var containingWidth
    @Environment(\.inheritedTextProperties) private var inherited
    @Environment(\.styleViewport) private var viewport

    var body: some View {
        let metrics = FieldsetFrameMetrics(component.properties)
        // The inherited list supplies `currentcolor` for a border without a colour.
        let style = StyleBuilder.build(from: InheritedText.merge(own: component.properties, inherited: inherited))
        let outer = fillWidth ?? containingWidth ?? rootWidth
        let width = max(0, outer - CGFloat(metrics.marginLeft + metrics.marginRight))
        let inner = max(0, width - CGFloat(metrics.left + metrics.right))
        return FieldsetFrameLayout(metrics: metrics, width: width) {
            // Subviews 0…3: the background and the three pieces of the border.
            (style.backgroundColor ?? Color.clear)
            bands(style, [.top, .leading])
            bands(style, [.top, .trailing])
            bands(style, [.leading, .trailing, .bottom])
            // 4: shrink-to-fit, so no fill width reaches it.
            child(0).environment(\.wptBlockFlowFillWidth, nil).environment(\.containingBlockWidth, inner)
            // 5: an ordinary block between the side borders.
            child(1).environment(\.wptBlockFlowFillWidth, inner).environment(\.containingBlockWidth, inner)
        }
        .padding(.leading, CGFloat(metrics.marginLeft))
        .padding(.trailing, CGFloat(metrics.marginRight))
    }

    /// The page's content width, for a frame no parent gave a width.
    private var rootWidth: CGFloat { CGFloat(viewport?.rootContainingBlock ?? 358) }

    /// The legend (0) or the content (1), free of what this box's parent sent it.
    private func child(_ index: Int) -> some View {
        ComponentHost(component: (component.children ?? [])[index])
            .environment(\.marginCollapseOverride, nil)
    }

    /// An empty box that paints only `edges` of the fieldset's border.
    private func bands(_ style: ComponentStyle, _ edges: Edge.Set) -> some View {
        var sides = style.borderSides ?? AllBordersConfig()
        if !edges.contains(.top) { sides.top = BorderSideConfig() }
        if !edges.contains(.trailing) { sides.end = BorderSideConfig() }
        if !edges.contains(.bottom) { sides.bottom = BorderSideConfig() }
        if !edges.contains(.leading) { sides.start = BorderSideConfig() }
        let ink = style.text.color ?? Color.black                                // CSS initial colour
        return Color.clear.engineBorderSides(sides, currentColor: ink).clipped()
    }
}

/// Subviews: background, top-left, top-right, sides-and-bottom, legend, content.
struct FieldsetFrameLayout: Layout {
    let metrics: FieldsetFrameMetrics
    let width: CGFloat

    /// Every subview's rectangle, and the frame's own height.
    private func plan(_ subviews: Subviews) -> (rects: [CGRect], height: CGFloat) {
        let left = CGFloat(metrics.left)
        let inset = left + CGFloat(metrics.padLeft)
        let inner = max(0, width - left - CGFloat(metrics.right))
        let legend = subviews[4].sizeThatFits(ProposedViewSize(width: inner, height: nil))
        let content = subviews[5].sizeThatFits(ProposedViewSize(width: inner, height: nil))
        let row = CGFloat(metrics.rowHeight(Double(legend.height)))
        let top = CGFloat(metrics.borderTop(Double(legend.height)))
        let natural = row + content.height + CGFloat(metrics.bottom)
        let height = metrics.height.map { CGFloat($0) } ?? natural
        let gapEnd = inset + legend.width                                        // the border resumes here
        let rects = [
            CGRect(x: 0, y: top, width: width, height: max(0, height - top)),
            CGRect(x: 0, y: top, width: inset, height: max(0, row - top)),
            CGRect(x: gapEnd, y: top, width: max(0, width - gapEnd), height: max(0, row - top)),
            CGRect(x: 0, y: row, width: width, height: max(0, height - row)),
            CGRect(x: inset, y: CGFloat(metrics.legendTop(Double(legend.height))),
                   width: legend.width, height: legend.height),
            CGRect(x: left, y: row, width: inner, height: content.height),
        ]
        return (rects, height)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        CGSize(width: width, height: plan(subviews).height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (view, rect) in zip(subviews, plan(subviews).rects) {
            let origin = CGPoint(x: bounds.minX + rect.minX, y: bounds.minY + rect.minY)
            view.place(at: origin, anchor: .topLeading, proposal: ProposedViewSize(rect.size))
        }
    }
}
