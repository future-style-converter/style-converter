//
//  MulticolWholeBoxes.swift
//  StyleEngine/columns — wave 60 (multicol-order).
//
//  Columns of boxes that may not be cut (`break-inside: avoid`, the usual cards of a
//  "masonry" page). css-multicol-1 §7.1: the content runs down the first column, then
//  down the second, and the columns are as low as that allows. The distribution put
//  every box in the shortest column instead, which changes the reading order.
//
//  Twin: columns/MulticolWholeBoxes.kt on Compose.
//

import Foundation

enum MulticolWholeBoxes {

    /// Does the box refuse to be cut (`break-inside: avoid`)?
    private static func refuses(_ child: IRComponent) -> Bool {
        guard let prop = child.properties.last(where: { $0.type == "BreakInside" }) else { return false }
        return ["AVOID", "AVOID_COLUMN"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(prop.data)))
    }

    /// One text and nothing else, without a height or a break of its own.
    private static func isText(_ child: IRComponent) -> Bool {
        child.children?.isEmpty != false && (child.text ?? "").contains { !$0.isWhitespace }
            && !child.properties.contains { ["Height", "BlockSize", "BreakAfter", "BreakBefore"].contains($0.type) }
    }

    /// Do all boxes of the flow refuse to be cut? Only then is a box in one place.
    static func holds(_ children: [IRComponent]) -> Bool { children.count > 1 && children.allSatisfy(refuses) }

    /// Is every box one text and nothing else, the usual list in columns, or (wave 64) one that refuses a cut? A line cannot
    /// be cut (css-break-3 §3), and a longer text stays whole here, but in the reading order.
    static func areTextsAndWholeBoxes(_ children: [IRComponent]) -> Bool {
        children.count > 1 && children.allSatisfy { isText($0) || refuses($0) && !$0.properties.contains { ["BreakAfter", "BreakBefore"].contains($0.type) } }
    }

    /// Are the boxes of different kinds, the headings, paragraphs, lists and cards of an article? They stay whole here,
    /// but in the reading order: first down the first column, then down the next. Boxes of a known size and floats
    /// belong to the older passes, and a box without words or a picture could be anything.
    static func areMixed(_ children: [IRComponent]) -> Bool {
        children.count > 1 && children.contains(where: holdsWords) && children.allSatisfy { child in
            TextAmongBlocks.isInFlowBlock(child) && !MarginCollapse.childIsFloated(child) && !ComponentRenderer.isOutOfFlow(child)
                && (holdsWords(child) || ReplacedImageContent.isCandidate(child))
                && !child.properties.contains { placed.contains($0.type) && !InertInitialValue.holds($0) && !isPictureHeight($0, child) }
        }
    }

    private static let placed: Set<String> = ["Height", "BlockSize", "MinHeight", "MinBlockSize", "BreakAfter", "BreakBefore", "ColumnSpan", "Clear", "Position"]

    private static func isPictureHeight(_ p: IRProperty, _ c: IRComponent) -> Bool { p.type == "Height" && ReplacedImageContent.isCandidate(c) }

    private static func holdsWords(_ c: IRComponent) -> Bool {
        (c.text ?? "").contains { !$0.isWhitespace } || (c.children ?? []).contains(where: holdsWords)
    }

    /// Do the boxes go down the columns in their order?
    static func runDown(_ children: [IRComponent]) -> Bool {
        holds(children) || areTextsAndWholeBoxes(children) || areMixed(children)
    }

    /// The margin that a box's measured height begins with: the one between it and the box before it.
    static func leads(_ children: [IRComponent], fontPx: Double) -> [Double] {
        var margins: [(top: Double, bottom: Double)] = []
        for child in children { margins.append(MulticolParagraphs.margins(child, fontPx: fontPx) ?? (0, 0)) }
        var gaps = MulticolParagraphs.gaps(margins)
        // The first one's stays: a container of columns holds the margins of its children.
        if !gaps.isEmpty { gaps[0] = 0 }
        return gaps
    }

    /// The margin under the last box, which its measured height ends with. At the end of a column a margin takes no room
    /// (css-break-3 §5.2), but the balanced height is a share of all the content, this margin with it (`columns`).
    static func trail(_ children: [IRComponent], fontPx: Double) -> Double {
        guard children.count > 1, let last = children.last else { return 0 }
        return max(0, MulticolParagraphs.margins(last, fontPx: fontPx)?.bottom ?? 0)
    }

    /// The boxes in order, in columns of the least height that holds them all. A margin at the top of a further column
    /// is cut off (css-break-3 §5.2), so a box that begins one stands `leads` higher.
    static func distribute(heights: [Double], columns: Int, leads: [Double] = []) -> [MulticolDistribution.Slot] {
        self.columns(heights: heights, count: columns, leads: leads, trail: 0).slots
    }

    /// The same with the height of the columns: what the boxes need, and no less than an equal share of the content and
    /// the margin `trail` under it. That is how high the container is, and the rules between the columns.
    static func columns(heights: [Double], count: Int, leads: [Double], trail: Double) -> (slots: [MulticolDistribution.Slot], height: Double) {
        let lead = { (i: Int) -> Double in i < leads.count ? leads[i] : 0 }
        var all = trail - lead(0)
        for h in heights { all += h }
        let share = all / Double(max(1, count))
        // The least height is that share, or the sum of some run of neighbours.
        var limits: Set<Double> = [share]
        for i in heights.indices {
            var sum = -lead(i)
            for h in heights[i...] { sum += h; if sum > share { limits.insert(sum) } }
        }
        for limit in limits.sorted() {
            if let slots = fill(heights, columns: max(1, count), limit: limit, lead: lead) { return (slots, limit) }
        }
        return (heights.map { _ in MulticolDistribution.Slot(columnIndex: 0, yOffsetPx: 0) }, heights.max() ?? 0)
    }

    private static func fill(_ heights: [Double], columns: Int, limit: Double,
                             lead: (Int) -> Double) -> [MulticolDistribution.Slot]? {
        var slots: [MulticolDistribution.Slot] = []
        var (column, y) = (0, 0.0)
        for (i, h) in heights.enumerated() {
            // A tenth of a pixel is rounding, not content.
            if y > 0, y + h > limit + 0.1 { (column, y) = (column + 1, -lead(i)) }
            guard column < columns, y + h <= limit + 0.1 else { return nil }
            slots.append(MulticolDistribution.Slot(columnIndex: column, yOffsetPx: y))
            y += h
        }
        return slots
    }
}
