//
//  LineShare.swift
//  StyleEngine/layout — wave 61 (repair R2: heights in per cent under a height that only the layout knows).
//
//  A stretched item of a flex row has a definite height (css-flexbox-1 §9.8), and so has the area of a grid item
//  (css-grid-1 §9): `height: 100%` or `calc(50% - 8px)` in it counts from that. Where the row is as high as its
//  content nobody knows the height before the row is laid out. So the box is as high as its content while the row
//  measures it, as css-sizing-3 §5.2.1 has it, and takes its share of what the row then proposes (FillsLine).
//
//  Content higher than the share makes the box higher here; in a browser it sticks out of it.
//

import SwiftUI

struct LineShare: Equatable {
    /// 0.5 for 50%, and the pixels beside it.
    let share: CGFloat
    let px: CGFloat

    func height(of line: CGFloat) -> CGFloat { max(0, share * line + px) }

    private static let heights: Set<String> = ["Height", "BlockSize"]

    /// The share `child` asks for, nil without one or for a box that no line can make higher (FillsLine).
    /// - isItem: a flex or grid container gives an item room for its margins, a block has taken them off already.
    static func of(_ child: IRComponent, isItem: Bool) -> LineShare? {
        guard let height = child.properties.last(where: { heights.contains($0.type) }), let found = read(height),
              found.share > 0, FillsLine.can(automatic(child), align: .stretch), !ComponentRenderer.isInlineAtom(child) else { return nil }
        // Padding and borders stand outside of the height of a content box.
        let edges = FlexOuterFacts.boxExtra(child.properties, horizontal: false)
        let margins = FlexOuterFacts.margins(child.properties)
        let outside = (margins.top + margins.bottom) * (isItem ? 1 : found.share)
        return LineShare(share: found.share, px: found.px + edges + outside)
    }

    private static func read(_ height: IRProperty) -> (share: CGFloat, px: CGFloat)? {
        if let text = height.data["expr"]?.stringValue { return LengthShare.split(text) }
        guard TableSpanGrid.isPercentage(height), let value = height.data["value"]?.doubleValue ?? height.data.doubleValue else { return nil }
        return (CGFloat(value / 100), 0)
    }

    /// `child` with an automatic height.
    static func automatic(_ child: IRComponent) -> IRComponent {
        child.withProperties(child.properties.filter { !heights.contains($0.type) })
    }

    /// Is `child` the one thing in a block that is as high as its line? Several would have to share it out.
    static func isAlone(_ child: IRComponent, in box: IRComponent, _ style: ComponentStyle, inFlow: Int) -> Bool {
        style.size.fillsLine && inFlow == 1 && (box.text ?? "").isEmpty && box.pseudos == nil && style.columns == nil
    }
}

/// Tells a grid that an item takes a share of its area.
struct LineShareValue: LayoutValueKey { static let defaultValue: LineShare? = nil }

/// Proposes the share of the proposed height; without one the content decides.
struct LineShareBox: ViewModifier {
    let share: LineShare?
    let child: IRComponent

    func body(content: Content) -> some View {
        if let share {
            // A layout hides the claims of what is in it: the grid reads them here.
            ShareLayout(share: share) { content }.stylePlacement(ItemPlacementExtractor.extract(from: child.properties))
        } else {
            content
        }
    }

    private struct ShareLayout: Layout {
        let share: LineShare

        private func room(_ proposal: ProposedViewSize) -> ProposedViewSize {
            guard let line = proposal.height, line.isFinite else { return ProposedViewSize(width: proposal.width, height: nil) }
            return ProposedViewSize(width: proposal.width, height: share.height(of: line))
        }

        func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
            subviews.first?.sizeThatFits(room(proposal)) ?? .zero
        }

        func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
            subviews.first?.place(at: bounds.origin, anchor: .topLeading, proposal: room(proposal))
        }
    }
}
