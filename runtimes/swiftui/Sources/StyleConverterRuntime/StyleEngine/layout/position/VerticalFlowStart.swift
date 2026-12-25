//
//  VerticalFlowStart.swift
//  StyleEngine/layout/position — wave 56 (lane L16, U5a): where content
//  STARTS in a vertical container.
//
//  An absolutely positioned box whose insets are all `auto` sits at its static
//  position: where it would have been placed in normal flow (css-position-3
//  §3.5.3). In a horizontal container that is the top-left corner, which is
//  what the overlay assumes for everybody. In a vertical one the blocks stack
//  sideways, so `vertical-rl` starts at the top RIGHT and `sideways-lr` at the
//  BOTTOM left (css-writing-modes-4 §2.1, §3.2). text-decoration-inset-012
//  and -013 — one absolute heading in such a block — drew their heading at the
//  top left on both natives.
//
//  Compose twin: layout/position/VerticalFlowStart.kt.
//

import SwiftUI

enum VerticalFlowStart {

    /// The container corner flow starts from; false/false is the top left.
    struct Corner: Equatable {
        let right: Bool
        let bottom: Bool
    }

    /// Displays that lay their children out by their own rules (flex and grid
    /// have their own static-position lanes); block containers are ours.
    private static let blockDisplays: Set<String> = ["BLOCK", "FLOW_ROOT", "INLINE_BLOCK", "LIST_ITEM"]

    /// The start corner of a writing mode, or nil for a horizontal one.
    /// Block start picks left or right, inline start picks top or bottom.
    static func corner(_ mode: WritingModeValue, rtl: Bool) -> Corner? {
        // Horizontal containers keep every existing lane.
        guard mode != .horizontalTb else { return nil }
        // The -rl modes stack their blocks from the right edge. Lines run
        // downwards, except in sideways-lr; `direction: rtl` reverses either.
        return Corner(right: mode == .verticalRl || mode == .sidewaysRl,
                      bottom: (mode == .sidewaysLr) != rtl)
    }

    /// The merged writing mode and direction of a declaration list.
    static func flow(_ properties: [IRProperty]) -> (mode: WritingModeValue, rtl: Bool) {
        (WritingModeExtractor.extract(from: properties)?.mode ?? .horizontalTb,
         DirectionExtractor.extract(from: properties)?.direction == .rightToLeft)
    }

    /// The corner for the out-of-flow children of this container, or nil when
    /// the container is not one this rule covers.
    ///
    /// - Parameters:
    ///   - properties: the container's inheritance-merged declarations.
    ///   - inFlowChildren: how many children take part in its flow: any of
    ///     them moves the static position away from the corner.
    ///   - hasText: its own text would do the same.
    static func containerCorner(_ properties: [IRProperty], inFlowChildren: Int, hasText: Bool) -> Corner? {
        guard isRelative(properties) else { return nil }
        return emptyCorner(properties, inFlowChildren: inFlowChildren, hasText: hasText)
    }

    /// The same corner for a container that is NOT positioned. Its absolute
    /// child belongs to an ancestor's containing block, but a static position
    /// is a place in THIS box's flow (css-position-3 §3.5.3).
    /// css-writing-modes/abs-pos-border-offset-001 and -002 (wave 57, L5 U5):
    /// 80 orange boxes, each holding one absolute pink box without insets.
    static func staticCorner(_ properties: [IRProperty], inFlowChildren: Int, hasText: Bool) -> Corner? {
        // Absolute, fixed and sticky containers keep their own lanes.
        guard (LayoutExtractor.extract(from: properties)?.position ?? .staticPos) == .staticPos else { return nil }
        return emptyCorner(properties, inFlowChildren: inFlowChildren, hasText: hasText)
    }

    /// `containerCorner` or `staticCorner`; the two exclude each other.
    static func hostCorner(_ properties: [IRProperty], inFlowChildren: Int, hasText: Bool) -> Corner? {
        containerCorner(properties, inFlowChildren: inFlowChildren, hasText: hasText)
            ?? staticCorner(properties, inFlowChildren: inFlowChildren, hasText: hasText)
    }

    /// The corner of a definite block container with nothing in its flow.
    private static func emptyCorner(_ properties: [IRProperty], inFlowChildren: Int, hasText: Bool) -> Corner? {
        // Only an empty flow leaves the static position at the very start.
        guard inFlowChildren == 0, !hasText, isDefiniteBlock(properties) else { return nil }
        let f = flow(properties)
        return corner(f.mode, rtl: f.rtl)
    }

    /// Is the box `position: relative`? The Compose twin asks this through its
    /// positioned-container branch.
    static func isRelative(_ properties: [IRProperty]) -> Bool {
        LayoutExtractor.extract(from: properties)?.position == .relative
    }

    /// A block container with a declared size on both axes: without one the
    /// far edges are not known when the child is placed.
    static func isDefiniteBlock(_ properties: [IRProperty]) -> Bool {
        let display = properties.last { $0.type == "Display" }
            .flatMap { ValueExtractors.extractKeyword($0.data) }?
            .uppercased().replacingOccurrences(of: "-", with: "_")
        if let display, !blockDisplays.contains(display) { return false }
        return declaresWidth(properties) && declaresHeight(properties)
    }

    /// A declared width, by its physical or its flow-relative name.
    static func declaresWidth(_ properties: [IRProperty]) -> Bool {
        declaresOneOf(["Width", isVertical(properties) ? "BlockSize" : "InlineSize"], properties)
    }

    /// A declared height, by its physical or its flow-relative name.
    static func declaresHeight(_ properties: [IRProperty]) -> Bool {
        declaresOneOf(["Height", isVertical(properties) ? "InlineSize" : "BlockSize"], properties)
    }

    /// Which axis a flow-relative size names depends on the used mode.
    private static func isVertical(_ properties: [IRProperty]) -> Bool {
        flow(properties).mode != .horizontalTb
    }

    /// `auto` is a keyword on this wire; anything else is a length.
    private static func declaresOneOf(_ types: [String], _ properties: [IRProperty]) -> Bool {
        types.contains { type in
            guard let p = properties.last(where: { $0.type == type }) else { return false }
            return ValueExtractors.extractKeyword(p.data)?.lowercased() != "auto"
        }
    }

    /// Does this child take part in no flow at all, insets or not?
    static func isOutOfFlow(_ child: [IRProperty]) -> Bool {
        let position = LayoutExtractor.extract(from: child)?.position
        return position == .absolute || position == .fixed
    }

    /// Is this child absolute with every inset `auto`? One declared inset and
    /// the ordinary inset anchoring owns the box.
    static func isStatic(_ child: [IRProperty]) -> Bool {
        LayoutExtractor.extract(from: child)?.position == .absolute
            && !OutOfFlowContainingBlock.declaresAnyInset(child)
    }

    /// The left edge of a `size`-px box in a `container`-px one.
    static func origin(_ container: CGFloat, _ size: CGFloat, atEnd: Bool) -> CGFloat {
        atEnd ? container - size : 0
    }
}

/// Fills the proposal — the container's box — and places its one subview at a
/// rule's own origin. Physical coordinates: the modifier below pins the layout
/// to left-to-right, because SwiftUI mirrors a `Layout` under rtl.
struct VerticalStaticLayout: Layout {
    /// (container size, child size) → the child's top-left corner.
    let origin: (CGSize, CGSize) -> CGPoint

    // An unbounded axis has no far edge and falls back to the child.
    private func box(_ p: ProposedViewSize, _ child: CGSize) -> CGSize {
        func pick(_ v: CGFloat?, _ own: CGFloat) -> CGFloat { v.flatMap { $0.isFinite ? $0 : nil } ?? own }
        return CGSize(width: pick(p.width, child.width), height: pick(p.height, child.height))
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        box(proposal, subviews.first?.sizeThatFits(.unspecified) ?? .zero)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        guard let child = subviews.first else { return }
        // Unspecified: the child is sized by its own declarations and content.
        let at = origin(bounds.size, child.sizeThatFits(.unspecified))
        child.place(at: CGPoint(x: bounds.minX + at.x, y: bounds.minY + at.y),
                    anchor: .topLeading, proposal: .unspecified)
    }
}

/// Mounts a view at a static position, or leaves it alone.
struct VerticalStaticModifier: ViewModifier {
    /// nil keeps the host exactly as it was.
    let origin: ((CGSize, CGSize) -> CGPoint)?
    /// The ambient direction, handed back to the content.
    @Environment(\.layoutDirection) private var direction

    func body(content: Content) -> some View {
        if let origin {
            VerticalStaticLayout(origin: origin) {
                content.environment(\.layoutDirection, direction)
            }
            .environment(\.layoutDirection, .leftToRight)
        } else {
            content
        }
    }
}
