//
//  StickyPaint.swift
//  StyleEngine/layout/position — wave 63: what covers what where a sticky box moves over its neighbours.
//
//  SwiftUI paints in document order. CSS 2.1 Appendix E paints the plain boxes first, then the positioned ones and the
//  stacking contexts by their `z-index`. Used only among boxes one of which may lie over the others with a sticky box in it.
//  Twin: StickyPaint.kt.
//

import SwiftUI

enum StickyPaint {

    /// Plain 0; positioned or a stacking context, with `z-index` auto or 0, between that and 1; any other `z-index` itself.
    /// Equal levels keep the order of the document.
    static func level(_ box: IRComponent, isItem: Bool = false) -> Double {
        // Without a box there is nothing to position or to fade (css-display-3 §2.5).
        if ContentsUnboxing.isDisplayContents(box.properties) {
            return (box.children ?? []).map { level($0, isItem: isItem) }.max() ?? 0
        }
        let isPositioned = ["RELATIVE", "ABSOLUTE", "FIXED", "STICKY"].contains(word(box, "Position"))
        let z = ItemPlacementExtractor.extract(from: box.properties).paint.zIndex.map { Double($0) } ?? 0
        if isPositioned || isItem, z != 0 { return z }
        if isPositioned || StackingContext.establishes(box.properties, isItem: isItem) { return 0.5 }
        // A box that is none for the document stands for what is in it.
        guard StickyLimit.passesThrough(box) else { return 0 }
        return (box.children ?? []).map { level($0) }.max() ?? 0
    }

    /// The levels of the boxes of one parent. The grid beside a caption that sticks is a plain box: its plain cells are under
    /// the caption, and its sticky ones over it (StickyGhost).
    static func levels(among boxes: [IRComponent], isItem: Bool = false) -> [Double] {
        var out = boxes.map { level($0, isItem: isItem) }
        if let grid = boxes.firstIndex(where: TableCaptionWrapper.isGrid), out.indices.contains(where: { $0 != grid && out[$0] != 0 }) { out[grid] = 0 }
        return out
    }

    /// The levels of the boxes of one parent (nil: the page), nil where none of them brings a sticky box over the others:
    /// then nothing is said and nothing changes. `free`: StickyAround.free.
    static func levels(_ children: [IRComponent], in parent: IRComponent? = nil, _ force: PlacedInForce, free: Set<String> = []) -> [Double]? {
        guard StickyLimit.anywhere(children, free: free) else { return nil }
        let shown = children.map(force.of)
        let isItem = parent.map(hasItems) ?? false
        let levels = levels(among: shown, isItem: isItem)
        return StickyLimit.reaches(children) || !lifting(shown, levels, free: free).isEmpty || !spilled(shown, levels, force, free: free).allSatisfy(\.isEmpty) ? levels : nil
    }

    /// Per box the levels in it that paint over a later neighbour: a sticky box at the end of its parent throws its shadow
    /// out of that, and is one stacking context with it (CSS 2.1 Appendix E).
    static func spilled(_ boxes: [IRComponent], _ levels: [Double], _ force: PlacedInForce, free: Set<String> = []) -> [Set<Double>] {
        boxes.indices.map { i in
            guard levels[i] == 0, i + 1 < boxes.count, let below = levels[(i + 1)...].min(), StickyLimit.anywhere([boxes[i]], free: free) else { return [] }
            return Set(shadowed(in: boxes[i], force).filter { $0 > below })
        }
    }

    /// The levels of the sticky boxes with a shadow around them that a plain `box` does not hold together.
    private static func shadowed(in box: IRComponent, _ force: PlacedInForce) -> [Double] {
        let isItem = hasItems(box)
        return (box.children ?? []).flatMap { written -> [Double] in
            let child = force.of(written), own = ownLevel(child, isItem: isItem)
            guard !StickyGhost.stays(child, isItem: isItem) else { return [] }
            guard own != 0 else { return shadowed(in: child, force) }
            let isSeen = BoxShadowExtractor.extract(from: child.properties)?.layers.contains { !$0.inset } ?? false
            return isSeen && isSticky(child) ? [own] : []
        }
    }

    /// The boxes that may lie over others with a sticky box in them: one that sticks, or one that is painted as a whole and
    /// can overlap. A stacking context is over the plain boxes with all that is in it (CSS 2.1 Appendix E).
    static func lifting(_ boxes: [IRComponent], _ levels: [Double], free: Set<String> = []) -> [Int] {
        let arePulled = boxes.contains(where: isPulled)
        return boxes.indices.filter { i in
            guard levels[i] != 0 else { return false }
            return StickyLimit.reaches([boxes[i]]) || (arePulled || leavesItsRoom(boxes[i])) && StickyLimit.anywhere([boxes[i]], free: free)
        }
    }

    /// Drawn beside the room it takes: transformed, or relative with an inset.
    private static func leavesItsRoom(_ box: IRComponent) -> Bool {
        StickyLimit.mayTurn(box) || position(box) == "RELATIVE" && box.properties.contains { StickyInsets.types.contains($0.type) }
    }

    /// A negative margin lays a box over the one before it, or the next one over it.
    private static func isPulled(_ box: IRComponent) -> Bool {
        box.properties.contains { ["MarginTop", "MarginBottom", "MarginBlockStart", "MarginBlockEnd"].contains($0.type) && ($0.data["px"]?.doubleValue ?? 0) < 0 }
    }

    /// Beside floats, which stand on layers of their own (`base`): the positioned boxes are above those (Appendix E).
    static func level(_ own: Double?, overFloats base: Double) -> Double {
        guard let own, own != 0 else { return base }
        return own > 0 ? own + 2 : own
    }

    /// How many positioned boxes should cover a sticky one and are drawn under it: the ones in a PLAIN block beside it, which
    /// is painted as a whole below the sticky box, where no copy shows them (StickyGhost).
    static func covered(_ written: [IRComponent], _ force: PlacedInForce) -> Int {
        guard StickyLimit.anywhere(written) else { return 0 }
        return covered(written.compactMap { shown($0, force) }, in: nil)
    }

    private static func shown(_ written: IRComponent, _ force: PlacedInForce) -> IRComponent? {
        let box = force.of(written)
        return word(box, "Display") == "NONE" ? nil : box.withChildren(box.children?.compactMap { shown($0, force) })
    }

    private static func covered(_ boxes: [IRComponent], in parent: IRComponent?) -> Int {
        let isItem = parent.map(hasItems) ?? false, levels = levels(among: boxes, isItem: isItem)
        let sticky = lifting(boxes, levels)
        var count = 0
        for i in boxes.indices where levels[i] == 0 && !sticky.isEmpty {
            let isCopied = StickyGhost.fits(boxes, in: parent) && StickyGhost.count(boxes[i]) <= StickyGhost.mostBoxes
            count += positioned(in: boxes[i], phrases: true).filter { inner in
                (inner.isPhrase || !isCopied) && sticky.contains { levels[$0] < inner.level || levels[$0] == inner.level && $0 < i }
            }.count
        }
        return boxes.reduce(count) { sum, box in sum + covered(box.children ?? [], in: box) }
    }

    /// The levels of the boxes that a plain `box` does not hold together and that a copy of it shows.
    static func positioned(in box: IRComponent, _ force: PlacedInForce) -> [Double] {
        positioned(in: box, phrases: false, force).map(\.level)
    }

    private static func positioned(in box: IRComponent, phrases: Bool, _ force: PlacedInForce = PlacedInForce()) -> [(level: Double, isPhrase: Bool)] {
        let isItem = hasItems(box)
        return (box.children ?? []).flatMap { written -> [(level: Double, isPhrase: Bool)] in
            let child = force.of(written), own = ownLevel(child, isItem: isItem)
            if StickyGhost.stays(child, isItem: isItem) {
                return phrases && own != 0 && !ComponentRenderer.isOutOfFlow(child) ? [(own, true)] : []
            }
            return own != 0 ? [(own, false)] : positioned(in: child, phrases: phrases, force)
        }
    }

    /// Without what is inside.
    static func ownLevel(_ box: IRComponent, isItem: Bool = false) -> Double { level(box.withChildren(nil), isItem: isItem) }

    static func hasItems(_ box: IRComponent) -> Bool {
        ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"].contains(word(box, "Display"))
    }

    static func position(_ box: IRComponent) -> String { word(box, "Position") }
    static func isSticky(_ box: IRComponent) -> Bool { position(box) == "STICKY" }

    static func word(_ box: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(box.properties.last { $0.type == type }?.data))
    }
}
