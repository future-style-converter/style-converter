//
//  StickyGhost.swift
//  StyleEngine/layout/position — wave 63: positioned boxes in a plain block that must cover a sticky box beside it.
//
//  In `header (sticky), main > .card (relative)` the cards are painted after the header and the ground of `main` before it
//  (CSS 2.1 Appendix E). A view is painted as a whole, so `main` is drawn a second time over the header, and of that copy
//  only the boxes of one paint level are seen. It stands in the same places, is cut by the same edges and sticks to the
//  same boxes, and it takes no room.
//

import SwiftUI

struct StickyGhost: Equatable {
    /// In a copy the level of the boxes that are seen; nil in the block itself.
    var only: Double?
    /// The levels that the copies show: the block itself does not, or a translucent box would lie on itself.
    var without: Set<Double> = []
    /// The next boxes are items of a flexbox or a grid.
    var hasItems = false

    var isCopy: Bool { only != nil }

    func shows(_ level: Double) -> Bool { !without.contains(level) && (only == nil || only == level) }

    /// `seen`: with all that is in it. `holds`: what is in it decides for itself, and in a copy the box is not painted.
    enum Role { case seen, holds, unseen }

    /// What a component does here.
    func role(_ written: IRComponent, _ force: PlacedInForce) -> Role {
        let box = force.of(written), own = StickyPaint.ownLevel(box, isItem: hasItems)
        if StickyGhost.stays(box, isItem: hasItems) { return isCopy ? .unseen : .seen }
        if own != 0 { return shows(own) ? .seen : .unseen }
        guard isCopy else { return .holds }
        let inner = inside(box)
        return (box.children ?? []).contains { inner.role($0, force) != .unseen } ? .holds : .unseen
    }

    /// For the children of `box`.
    func inside(_ box: IRComponent) -> StickyGhost {
        var out = self
        out.hasItems = StickyPaint.hasItems(box) || hasItems && ContentsUnboxing.isDisplayContents(box.properties)
        return out
    }

    /// No copy can show it: a phrase is drawn by its line. An absolute box with an inset has left its wrapper already
    /// (AncestorLift) and is painted over all blocks.
    static func stays(_ box: IRComponent, isItem: Bool) -> Bool {
        if box.isMade && box.id.hasSuffix(AncestorLift.place) || !isItem && StickyLimit.isPhrase(box) && !ContentsUnboxing.isDisplayContents(box.properties) { return true }
        return ComponentRenderer.isOutOfFlow(box) && box.properties.contains { StickyInsets.types.contains($0.type) }
    }

    /// More boxes than this are not drawn twice.
    static let mostBoxes = 300

    /// Can the layout of `parent` (nil: the page) take a copy beside a child? A line and a row of floats cannot.
    static func fits(_ boxes: [IRComponent], in parent: IRComponent?) -> Bool {
        guard let parent else { return true }
        if StickyPaint.hasItems(parent) { return !["WRAP", "WRAP_REVERSE"].contains(StickyPaint.word(parent, "FlexWrap")) }
        return TableBoxTree.roleOf(parent.properties, sourceTag: parent.meta?.sourceTag) == .none
            && !boxes.contains { MarginCollapse.childIsFloated($0) || StickyLimit.isPhrase($0) }
            && !parent.properties.contains { ["ColumnCount", "ColumnWidth", "RowGap"].contains($0.type) }
    }

    /// For each of the boxes of one parent the levels of the copies it needs; empty almost always.
    static func levels(_ boxes: [IRComponent], isItem: Bool = false, _ force: PlacedInForce, free: Set<String> = []) -> [[Double]] {
        let shown = boxes.map(force.of), own = StickyPaint.levels(among: shown, isItem: isItem)
        let sticky = StickyPaint.lifting(shown, own, free: free)
        let spilled = StickyPaint.spilled(shown, own, force, free: free)
        guard !sticky.isEmpty || !spilled.allSatisfy(\.isEmpty) else { return boxes.map { _ in [] } }
        return shown.indices.map { i in
            guard own[i] == 0 else { return [] }
            guard count(shown[i]) <= mostBoxes else { return [] }
            let inside = Set(StickyPaint.positioned(in: shown[i], force))
            return inside.filter { level in spilled[i].contains(level) || sticky.contains { own[$0] < level || own[$0] == level && $0 < i } }.sorted()
        }
    }

    static func count(_ box: IRComponent) -> Int { (box.children ?? []).reduce(1) { $0 + count($1) } }

    /// The declarations of a box that only holds one: nothing of it is painted, and its size stays.
    static func unpainted(_ properties: [IRProperty]) -> [IRProperty] {
        let sides = ["Top", "Right", "Bottom", "Left"]
        let kept = properties.filter { p in !paints.contains { p.type.hasPrefix($0) } && !sides.contains { p.type == "Border\($0)Color" } }
        return kept + sides.filter { side in properties.contains { $0.type == "Border\(side)Style" } }
            .map { IRProperty(type: "Border\($0)Color", data: TableSpanGrid.transparent) }
    }

    private static let paints = ["BackgroundColor", "BackgroundImage", "BoxShadow", "Outline", "BorderImage", "ColumnRule", "RowRule"]
}

private struct StickyGhostKey: EnvironmentKey { static let defaultValue: StickyGhost? = nil }

extension EnvironmentValues {
    /// Set in the second copy of a block.
    var stickyGhost: StickyGhost? {
        get { self[StickyGhostKey.self] }
        set { self[StickyGhostKey.self] = newValue }
    }
}

/// The letters of a line in a copy that shows a box on that line.
struct UnseenLetters: ViewModifier {
    let isOn: Bool
    @ViewBuilder func body(content: Content) -> some View { if isOn { content.opacity(0) } else { content } }
}

/// The last modifier of a child: its paint level, and the copies of it that are painted on others.
struct StickyLevel: ViewModifier {
    let level: Double?
    /// The child, where the view is that child alone.
    var of: IRComponent?
    var copies: [Double] = []
    /// The child stands in a stack without gaps, and not in a StickyCopies.
    var inStack = true

    func body(content: Content) -> some View {
        if let level {
            if copies.isEmpty { content.paintLevel(level, of: of) } else { content.modifier(StickyCopied(level: level, of: of, copies: copies, inStack: inStack)) }
        } else {
            content
        }
    }
}

extension View {
    /// Of two `zIndex` the inner one counts: a box without a level must not say 0.
    @ViewBuilder
    func ownLevel(_ level: Double?) -> some View {
        if let level { zIndex(level) } else { self }
    }

    /// Paints this view, which is `box`, at `level` among its neighbours, whatever `z-index` the box says itself.
    @ViewBuilder
    func paintLevel(_ level: Double, of box: IRComponent?) -> some View {
        if let box, box.mayHaveLevel {
            transformEnvironment(\.stickyAround) { $0?.level = StickyAround.Level(id: box.id, value: level) }.zIndex(level)
        } else {
            zIndex(level)
        }
    }
}

private extension IRComponent {
    /// Does it say a `z-index`, now or in a media block or a state?
    var mayHaveLevel: Bool {
        let more = (media ?? []).flatMap(\.properties) + (selectors ?? []).flatMap(\.properties)
        return (properties + more).contains { $0.type == "ZIndex" }
    }
}

private struct StickyCopied: ViewModifier {
    let level: Double
    let of: IRComponent?
    let copies: [Double]
    let inStack: Bool
    /// This block may be in a copy of one around it.
    @Environment(\.stickyGhost) private var around

    func body(content: Content) -> some View {
        let whole = around ?? StickyGhost()
        content.environment(\.stickyGhost, StickyGhost(only: whole.only, without: whole.without.union(copies), hasItems: !inStack)).paintLevel(level, of: of)
        ForEach(copies.filter(whole.shows), id: \.self) { copy in
            let ghost = content.environment(\.stickyGhost, StickyGhost(only: copy, hasItems: !inStack))
            if inStack {
                // A box of its own: no `zIndex` gets out of it.
                NoRoomAbove { ghost }.zIndex(copy)
            } else {
                ghost.layoutValue(key: IsStickyCopy.self, value: true).paintLevel(copy, of: of)
            }
        }
    }
}

private struct IsStickyCopy: LayoutValueKey { static let defaultValue = false }

/// `base` with copies among its children: each stands exactly where the child before it stands, and counts for nothing.
struct StickyCopies<Base: Layout>: Layout {
    let base: Base

    private func own(_ all: Subviews) -> [Int] { all.indices.filter { !all[$0][IsStickyCopy.self] } }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let own = subviews[own(subviews)]
        var cache = base.makeCache(subviews: own)
        return base.sizeThatFits(proposal: proposal, subviews: own, cache: &cache)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let own = own(subviews)
        // The children themselves last: a view is where it was put last.
        for copy in subviews.indices where subviews[copy][IsStickyCopy.self] {
            guard let of = own.lastIndex(where: { $0 < copy }) else { continue }
            var with = own
            with[of] = copy
            place(subviews[with], in: bounds, proposal)
        }
        place(subviews[own], in: bounds, proposal)
    }

    private func place(_ views: Subviews, in bounds: CGRect, _ proposal: ProposedViewSize) {
        var cache = base.makeCache(subviews: views)
        base.placeSubviews(in: bounds, proposal: proposal, subviews: views, cache: &cache)
    }

    func explicitAlignment(of guide: VerticalAlignment, in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGFloat? {
        let own = subviews[own(subviews)]
        var cache = base.makeCache(subviews: own)
        return base.explicitAlignment(of: guide, in: bounds, proposal: proposal, subviews: own, cache: &cache)
    }

    func explicitAlignment(of guide: HorizontalAlignment, in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGFloat? {
        let own = subviews[own(subviews)]
        var cache = base.makeCache(subviews: own)
        return base.explicitAlignment(of: guide, in: bounds, proposal: proposal, subviews: own, cache: &cache)
    }

    /// `base` itself where there is no copy.
    @ViewBuilder
    static func around<Content: View>(_ base: Base, _ hasCopies: Bool, @ViewBuilder _ content: () -> Content) -> some View {
        if hasCopies { StickyCopies(base: base) { content() } } else { base { content() } }
    }
}

/// Draws its content above itself, as large as the stack would make it, and has no height or width.
private struct NoRoomAbove: Layout {
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize { .zero }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for view in subviews { view.place(at: bounds.origin, anchor: .bottomLeading, proposal: ProposedViewSize(width: proposal.width, height: nil)) }
    }
}
