//
//  VerticalBlockStartChild.swift
//  StyleEngine/layout/position — wave 56 (lane L16, U3): the one in-flow child
//  of a vertical container that declares its own writing mode, and the absolute
//  box inside that child.
//
//  css-writing-modes/abs-pos-border-offset-003: a green 80 × 100 `vertical-rl`
//  block holds one auto-sized child with transparent borders; the child holds
//  a 10 × 20 box and an inset-free absolute blue one. Two things were wrong:
//    1. The child was laid out as a full-width block at the left. Its block
//       axis is the container's horizontal one, so it is as wide as its
//       content and sits at the container's block start — the RIGHT edge in
//       `-rl` (css-writing-modes-4 §7.3).
//    2. The blue box was put at the child's top-left corner. Its static
//       position is AFTER the 10 × 20 box (css-position-3 §3.5.3).
//
//  Compose twin: layout/position/VerticalBlockStartChild.kt.
//

import SwiftUI

/// The id of the child this rule placed, so only ITS absolute children — not
/// those of a box further down — take the static slot.
private struct VerticalBlockStartOwnerKey: EnvironmentKey {
    static let defaultValue: String? = nil
}

extension EnvironmentValues {
    /// See VerticalBlockStartOwnerKey.
    var verticalBlockStartOwner: String? {
        get { self[VerticalBlockStartOwnerKey.self] }
        set { self[VerticalBlockStartOwnerKey.self] = newValue }
    }
}

enum VerticalBlockStartChild {

    /// Declarations that size or place the child by other rules.
    private static let ownLaneTypes: Set<String> = ["Float", "Display"]

    /// The sizes that can fix the child's width, by any name.
    private static let widthTypes: Set<String> = ["Width", "InlineSize", "BlockSize"]

    /// The corner the child is placed from, or nil when this pair of boxes is
    /// not the shape above. Deliberately narrow: exactly one in-flow child, so
    /// there is no sibling whose extent would have to be stacked first.
    ///
    /// - Parameters:
    ///   - container: the container's inheritance-merged declarations.
    ///   - inFlow: its in-flow children.
    static func corner(_ container: [IRProperty], inFlow: [IRComponent],
                       hasText: Bool) -> VerticalFlowStart.Corner? {
        // Own text would be a sibling line.
        guard inFlow.count == 1, let child = inFlow.first, !hasText,
              VerticalFlowStart.isRelative(container),
              VerticalFlowStart.isDefiniteBlock(container) else { return nil }
        // The child's OWN mode is what makes its flow a separate one; without
        // it the box stays in the container's modeled vertical flow.
        guard child.properties.contains(where: { $0.type == "WritingMode" }) else { return nil }
        // A float or another display keeps its own lane.
        guard !child.properties.contains(where: { ownLaneTypes.contains($0.type) }) else { return nil }
        // A declared size is fine when it covers both axes and nothing in the
        // child has to be placed AFTER its content, whose extent a sized box
        // no longer tells (wave 57, L5 U5: abs-pos-border-offset-001 / -002).
        if child.properties.contains(where: { widthTypes.contains($0.type) }) {
            guard VerticalFlowStart.isDefiniteBlock(child.properties),
                  !absoluteAfterContent(child) else { return nil }
        }
        // Text in the child needs an available width this rule does not give.
        guard !hasAnyText(child) else { return nil }
        let f = VerticalFlowStart.flow(container)
        return VerticalFlowStart.corner(f.mode, rtl: f.rtl)
    }

    /// Does an inset-free absolute box of `c` stand behind in-flow content?
    private static func absoluteAfterContent(_ c: IRComponent) -> Bool {
        let children = (c.children ?? []).map(\.properties)
        return children.contains(where: VerticalFlowStart.isStatic)
            && !children.allSatisfy(VerticalFlowStart.isOutOfFlow)
    }

    /// Is there text anywhere in this box?
    private static func hasAnyText(_ c: IRComponent) -> Bool {
        !(c.text ?? "").isEmpty || (c.children ?? []).contains(where: hasAnyText)
    }

    /// Where an absolute box of this component goes, given the component's own
    /// box (border band already taken off) and the absolute box's size; nil
    /// when `owner` is not this component or the box declares an inset.
    ///
    /// The component is exactly as large as its in-flow content along its
    /// block axis, so "after the content" is its far edge on that axis; the
    /// box then grows away from the start corner of the component's own mode.
    static func slot(owner: String?, component: IRComponent, merged: [IRProperty],
                     child: IRComponent) -> ((CGSize, CGSize) -> CGPoint)? {
        guard let owner, owner == component.id, VerticalFlowStart.isStatic(child.properties) else { return nil }
        let f = VerticalFlowStart.flow(merged)
        // No content: the start itself, not the far edge of a sized box.
        let empty = (component.children ?? []).allSatisfy { VerticalFlowStart.isOutOfFlow($0.properties) }
        guard let from = VerticalFlowStart.corner(f.mode, rtl: f.rtl) else {
            // Horizontal: below the content, at the inline start.
            return { box, size in CGPoint(x: VerticalFlowStart.origin(box.width, size.width, atEnd: f.rtl),
                                          y: empty ? 0 : box.height) }
        }
        if empty {
            return { box, size in CGPoint(x: VerticalFlowStart.origin(box.width, size.width, atEnd: from.right),
                                          y: VerticalFlowStart.origin(box.height, size.height, atEnd: from.bottom)) }
        }
        // Vertical: beside the content, growing on from it.
        return { box, size in CGPoint(x: from.right ? -size.width : box.width,
                                      y: VerticalFlowStart.origin(box.height, size.height, atEnd: from.bottom)) }
    }
}
