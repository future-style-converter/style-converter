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

    /// Do all boxes of the flow refuse to be cut? Only then is a box in one place.
    static func holds(_ children: [IRComponent]) -> Bool {
        children.count > 1 && children.allSatisfy { child in
            guard let prop = child.properties.last(where: { $0.type == "BreakInside" }) else { return false }
            return ["AVOID", "AVOID_COLUMN"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(prop.data)))
        }
    }

    /// Is every box one text and nothing else, the usual list in columns? A line cannot be cut
    /// (css-break-3 §3), and a longer text stays whole here, but in the reading order.
    static func areTexts(_ children: [IRComponent]) -> Bool {
        children.count > 1 && children.allSatisfy { child in
            child.children?.isEmpty != false && (child.text ?? "").contains { !$0.isWhitespace }
                && !child.properties.contains { ["Height", "BlockSize", "BreakAfter", "BreakBefore"].contains($0.type) }
        }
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
    static func runDown(_ children: [IRComponent]) -> Bool { holds(children) || areTexts(children) || areMixed(children) }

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
    /// (css-break-3 §5.2): Chrome neither balances with it nor makes the container higher for it.
    static func trail(_ children: [IRComponent], fontPx: Double) -> Double {
        guard children.count > 1, let last = children.last else { return 0 }
        return max(0, MulticolParagraphs.margins(last, fontPx: fontPx)?.bottom ?? 0)
    }

    /// The boxes in order, in columns of the least height that holds them all. A margin at the top of a further column
    /// is cut off (css-break-3 §5.2), so a box that begins one stands `leads` higher.
    static func distribute(heights: [Double], columns: Int, leads: [Double] = []) -> [MulticolDistribution.Slot] {
        // The least height is the sum of some run of neighbours.
        var sums: Set<Double> = []
        let lead = { (i: Int) -> Double in i < leads.count ? leads[i] : 0 }
        for i in heights.indices {
            var sum = -lead(i)
            for h in heights[i...] { sum += h; sums.insert(sum) }
        }
        for limit in sums.sorted() {
            if let slots = fill(heights, columns: max(1, columns), limit: limit, lead: lead) { return slots }
        }
        return heights.map { _ in MulticolDistribution.Slot(columnIndex: 0, yOffsetPx: 0) }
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
