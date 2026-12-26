//
//  VerticalInlineLine.swift
//  Renderer — wave 57 (lane L6, U2): a check box or radio button and its label
//  on ONE vertical line.
//
//  Inline-level boxes follow each other along the INLINE axis, which runs down
//  in a vertical mode (css-writing-modes-4 §6). The stack reserved the control
//  its own block line and the label's -30 px margin its full height
//  (css-writing-modes/forms/{checkbox,radio}-appearance-native-vertical-*-
//  baseline.optional).
//
//  Scope, on purpose narrow: `vertical-rl`/`-lr`, ltr, no own text, and only
//  such controls and bare text leaves as children. Everything else keeps its
//  flow. Compose twin: core/renderer/VerticalInlineLine.kt.
//

import SwiftUI

struct VerticalInlineLine: Equatable {
    /// Side of a check box or radio button, HTML UA sheet.
    static let controlPx: CGFloat = 13
    /// How far a sideways line box reaches to the left of its alphabetic
    /// baseline, as a share of its thickness: descent plus half the leading.
    /// Taken from the strut the inline rows use (4 of 20 px).
    ///
    /// LIMIT: that strut is the reference page's default face at 16 px with
    /// `line-height: normal`. Any other face, or a declared line-height, puts its
    /// baseline elsewhere in the line; the size alone scales with the thickness.
    private static let underShare: CGFloat = {
        let line = UAWidgetIntrinsics.strutAscentPx + UAWidgetIntrinsics.strutDescentPx
        return CGFloat(UAWidgetIntrinsics.strutDescentPx / line)
    }()

    /// One child: a control with its UA margins, or a label (all zero).
    struct Item: Equatable {
        var control = false
        var top: CGFloat = 0
        var bottom: CGFloat = 0
        var left: CGFloat = 0
        var right: CGFloat = 0
        /// A label's negative block-side margins: drawn as an offset by its own
        /// margin modifier, so only the room they give back is counted here.
        var pull: CGFloat = 0
        /// The collapsed white space between this child and the next.
        var space: CGFloat = 0
    }

    /// Where each child goes, and how big the line is.
    struct Placement: Equatable {
        var origins: [CGPoint] = []
        var size: CGSize = .zero
    }

    /// The children of the line, in order.
    let items: [Item]
    /// `sideways` keeps the alphabetic baseline, every other orientation aligns
    /// on the central one (css-writing-modes-4 §4.3).
    let central: Bool

    /// The line of `component` (`effective` = its merged properties), or nil
    /// when the container is not one of the covered shape.
    static func of(_ component: IRComponent, effective: [IRProperty]) -> VerticalInlineLine? {
        guard let children = component.children, !children.isEmpty, component.text?.isEmpty != false,
              let mode = WritingModeExtractor.extract(from: effective)?.mode,
              mode == .verticalRl || mode == .verticalLr,
              // rtl starts at the bottom; no corpus line of this shape does.
              ValueExtractors.normalize(ValueExtractors.extractKeyword(
                effective.last { $0.type == "Direction" }?.data)) != "RTL" else { return nil }
        var items: [Item] = []
        for (i, child) in children.enumerated() {
            guard let item = item(child, last: i == children.count - 1) else { return nil }
            items.append(item)
        }
        guard items.contains(where: \.control) else { return nil }
        let orientation = TextOrientationExtractor.extract(from: effective)?.value ?? .mixed
        return VerticalInlineLine(items: items, central: orientation != .sideways)
    }

    /// One child as an `Item`, or nil when it is neither kind.
    private static func item(_ child: IRComponent, last: Bool) -> Item? {
        let spaced = !last && child.meta?.role == "ws-after"
        let space = spaced ? CGFloat(UAWidgetIntrinsics.atomGapPx) : 0
        let kind = ComponentRenderer.atomKindOf(child)
        if kind == .checkbox || kind == .radio {
            // A control with its own style is not the UA box measured here.
            guard child.properties.isEmpty else { return nil }
            let radio = kind == .radio
            return Item(control: true, top: 3, bottom: radio ? 0 : 3, left: radio ? 5 : 4, right: 3, space: space)
        }
        // A label; an out-of-flow box takes no place on the line.
        guard VerticalInlineLeaf.isInline(child),
              !child.properties.contains(where: { $0.type == "Position" || $0.type == "Float" }) else { return nil }
        func negative(_ type: String) -> CGFloat {
            min(0, ValueExtractors.extractPx(child.properties.last { $0.type == type }?.data) ?? 0)
        }
        return Item(pull: negative("MarginTop") + negative("MarginBottom"), space: space)
    }

    /// Children one below the other, aligned on the shared baseline.
    func place(_ sizes: [CGSize]) -> Placement {
        // How far each child reaches left of the baseline …
        let under: [CGFloat] = zip(items, sizes).map { item, size in
            if central { return item.left + size.width / 2 }
            // (a replaced box stands with its margin edge on the baseline)
            return item.control ? item.left : size.width * Self.underShare
        }
        let left = under.max() ?? 0
        var right: CGFloat = 0
        var origins: [CGPoint] = []
        var cursor: CGFloat = 0
        for (i, size) in sizes.enumerated() where i < items.count {
            let item = items[i]
            // … and right of it.
            let outer = item.left + size.width + item.right
            right = max(right, outer - under[i])
            origins.append(CGPoint(x: Self.whole(left - under[i] + item.left),
                                   y: Self.whole(cursor + item.top)))
            let taken = item.top + size.height + item.bottom
            cursor += taken + item.pull + item.space
        }
        return Placement(origins: origins,
                         size: CGSize(width: Self.whole(left + right), height: Self.whole(max(0, cursor))))
    }

    /// Nearest pixel, halves up for negatives too (as the Compose twin).
    private static func whole(_ v: CGFloat) -> CGFloat { (v + 0.5).rounded(.down) }
}

/// The line as a layout: one subview per item, in order.
struct VerticalInlineLineLayout: Layout {
    let line: VerticalInlineLine

    /// Labels take their own size; a control has the UA one.
    private func proposal(_ i: Int) -> ProposedViewSize {
        guard i < line.items.count, line.items[i].control else { return .unspecified }
        return ProposedViewSize(width: VerticalInlineLine.controlPx, height: VerticalInlineLine.controlPx)
    }

    private func sizes(_ subviews: Subviews) -> [CGSize] {
        subviews.indices.map { i in
            i < line.items.count && line.items[i].control
                ? CGSize(width: VerticalInlineLine.controlPx, height: VerticalInlineLine.controlPx)
                : subviews[i].sizeThatFits(.unspecified)
        }
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        line.place(sizes(subviews)).size
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        let at = line.place(sizes(subviews)).origins
        for (i, origin) in at.enumerated() {
            subviews[i].place(at: CGPoint(x: bounds.minX + origin.x, y: bounds.minY + origin.y),
                              anchor: .topLeading, proposal: self.proposal(i))
        }
    }
}
