//
//  VerticalColumnBaseline.swift
//  StyleEngine/layout/flexbox — wave 57 (lane L15, U9): the one item of a
//  wrapping `flex-direction: column` box whose text runs vertically and
//  right-to-left, aligned by baseline.
//
//  In vertical writing a column's cross axis is the vertical one, and with
//  `direction: rtl` it starts at the BOTTOM (css-flexbox-1 §5.1,
//  css-writing-modes-4 §2). An item in a column shares no baseline with its
//  line, so `baseline` falls back to `start` (css-align-3 §9.3): the bottom
//  edge, whatever flex-wrap says. The runtime laid the item at the top
//  (flex-align-baseline-column-vert-{lr,rl}-rtl-wrap-reverse).
//
//  Only this shape: several items, or another alignment, need real vertical
//  flex layout, which neither native has.
//  Compose twin: layout/flexbox/VerticalColumnBaseline.kt.
//

import SwiftUI

enum VerticalColumnBaseline {

    /// How far (px) the item moves down from the top of the box, or nil when
    /// the box is not of this shape.
    ///
    /// - Parameters:
    ///   - container: the flex box's inheritance-merged declarations.
    ///   - inFlow: its in-flow children.
    static func drop(_ container: [IRProperty], inFlow: [IRComponent], hasText: Bool) -> CGFloat? {
        // Own text would be a second item.
        guard inFlow.count == 1, let item = inFlow.first, !hasText else { return nil }
        // The Compose mount that applies the drop is a positioned box's.
        guard VerticalFlowStart.isRelative(container) else { return nil }
        guard ["FLEX", "INLINE_FLEX"].contains(word(container, "Display")),
              word(container, "FlexDirection") == "COLUMN",
              ["WRAP", "WRAP_REVERSE"].contains(word(container, "FlexWrap")),
              word(container, "AlignItems") == "BASELINE" else { return nil }
        let flow = VerticalFlowStart.flow(container)
        // Only a mode whose lines start at the bottom moves the item.
        guard VerticalFlowStart.corner(flow.mode, rtl: flow.rtl)?.bottom == true else { return nil }
        // The item's own alignment, or a margin on the axis, changes the answer.
        guard !item.properties.contains(where: { ownPlace.contains($0.type) }) else { return nil }
        guard let room = height(container), let size = height(item.properties) else { return nil }
        return room - size
    }

    /// Declarations of the item that this rule does not weigh in.
    private static let ownPlace: Set<String> = [
        "AlignSelf", "MarginTop", "MarginBottom", "MarginInlineStart", "MarginInlineEnd"
    ]

    /// A keyword as the wire spells it; "" when absent.
    private static func word(_ props: [IRProperty], _ type: String) -> String {
        let raw = props.last { $0.type == type }?.data.stringValue ?? ""
        return raw.uppercased().replacingOccurrences(of: "-", with: "_")
    }

    /// The declared px height; every other size is unknown here.
    private static func height(_ props: [IRProperty]) -> CGFloat? {
        guard let object = props.last(where: { $0.type == "Height" })?.data.objectValue,
              let px = object["px"]?.doubleValue else { return nil }
        return CGFloat(px)
    }
}

/// Moves the item without changing the room it takes; nil is the identity.
struct VerticalColumnBaselineDrop: ViewModifier {
    let drop: CGFloat?

    @ViewBuilder
    func body(content: Content) -> some View {
        if let drop { content.offset(y: drop) } else { content }
    }
}
