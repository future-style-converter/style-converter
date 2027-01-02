//
//  MulticolParagraphs.swift
//  StyleEngine/columns — wave 60 (paragraphs-are-not-cut-between-columns).
//
//  `columns: 2` around a heading and some paragraphs, the usual article. A column ends behind a
//  line, not behind a box (css-break-3 §4.4 class C break points): the distribution moved whole paragraphs
//  and left the heading alone in the first column. The blocks are texts whose lines are counted
//  before the layout, so the strip they make can be cut between two lines and shown in one window
//  per column (MulticolSliceWindows). Columns are as low as the content allows (css-multicol-1 §7.1),
//  a break keeps two lines on both sides of it (`orphans`, `widows`, css-break-3 §3.3), and a margin
//  at a break is gone (§5.2).
//
//  A list item is a block like the others; its mark stands before the column, where the window
//  is open (`isList`).
//
//  Left to the others: a block with children other than plain inline ones, a box of its own, a
//  declared height or an own break rule.
//

import CoreGraphics

enum MulticolParagraphs {

    /// One text block of the strip.
    struct Block: Equatable {
        /// The space in front of it after collapsing; how many lines; how high one is.
        var gap: Double, lines: Int, height: Double
        /// What it says about breaks (MulticolBreakRules).
        var rules = MulticolBreakRules()
    }

    /// One column: a band of the strip.
    struct Band: Equatable { var top: Double, bottom: Double }

    private static let own: Set<String> = [
        "Height", "BlockSize", "MinHeight", "MaxHeight", "Width", "MaxWidth", "ColumnSpan",
        "BackgroundImage", "Float", "Position", "Transform", "WritingMode",
        "WebkitLineClamp", "LineClamp", "MaxLines", "MarginLeft", "MarginRight", "MarginInlineStart", "MarginInlineEnd",
    ]

    /// Can `child` be cut between its lines?
    static func isText(_ child: IRComponent, ruled: Bool = false) -> Bool {
        guard MulticolBreakRules.reads(child), child.pseudos == nil, (letters(child) ?? "").contains(where: { !$0.isWhitespace }),
              ["p", "div", "li", "h1", "h2", "h3", "h4", "h5", "h6"].contains(child.meta?.sourceTag?.lowercased() ?? "div"),
              ["BLOCK", "LIST_ITEM", nil].contains(MarginCollapse.rawDisplayKeyword(child)) else { return false }
        return !child.properties.contains { p in
            // A ground is cut with its lines; without a rule about breaks the older paths have it.
            if p.type == "BackgroundColor" { return !ruled && !InertInitialValue.holds(p) }
            guard own.contains(p.type) || p.type.hasPrefix("Padding") || p.type.hasPrefix("Border") else { return false }
            return ValueExtractors.extractPx(p.data) != 0 && !InertInitialValue.holds(p)
        }
    }

    /// The text of a block that holds nothing else but line breaks, which are kept as such, and, in a list, links and
    /// other words in the letters of the item.
    static func letters(_ child: IRComponent) -> String? {
        guard let children = child.children, !children.isEmpty else { return child.text }
        let isItem = child.meta?.sourceTag?.lowercased() == "li"
        guard children.allSatisfy({ AnonymousLine.isBreak($0) || isItem && isPlainWord($0) }), let runs = child.meta?.runs else {
            // One link is the whole item.
            return isItem && child.meta?.runs == nil && children.count == 1 && isPlainWord(children[0]) ? children[0].text : nil
        }
        let words = { (name: String) -> String in children.first { $0.name == name || $0.id == name }?.text ?? "\n" }
        return runs.map { $0.child.map(words) ?? $0.text ?? "" }.joined()
    }

    private static let plainWords: Set<String> = ["a", "span", "em", "i"]
    private static let wordTypes: Set<String> = ["Color", "TextDecorationLine", "TextDecorationColor", "TextDecorationStyle", "FontStyle", "Cursor"]

    /// An inline word whose letters are as wide as those around it.
    private static func isPlainWord(_ c: IRComponent) -> Bool {
        plainWords.contains(c.meta?.sourceTag?.lowercased() ?? "") && c.children?.isEmpty != false && c.pseudos == nil
            && c.text?.isEmpty == false && c.properties.allSatisfy { wordTypes.contains($0.type) }
    }

    /// The one plain box around all blocks of a container: `<div class="columns"><ul>…`. The strip is that box then; its
    /// blocks are the ones that are cut.
    struct Wrapper { let blocks: [IRComponent], top: Double, across: Double, collapses: Bool }

    static func wrapper(_ children: [IRComponent], fontPx: Double) -> Wrapper? {
        let tag = children.first?.meta?.sourceTag?.lowercased() ?? "div"
        guard children.count == 1, let box = children.first, let inner = box.children, inner.count > 1, box.text?.isEmpty != false,
              box.meta?.runs == nil, box.pseudos == nil,
              ["ul", "ol", "div", "section"].contains(tag), ["BLOCK", nil].contains(MarginCollapse.rawDisplayKeyword(box)),
              box.properties.allSatisfy({ wrapping.contains($0.type) || $0.type.hasPrefix("ListStyle") || InertInitialValue.holds($0)
                                            || InheritedText.inheritedTypes.contains($0.type) }),
              let margin = margins(box, fontPx: fontPx) else { return nil }
        func px(_ type: String, _ sheet: Double = 0) -> Double? {
            guard let said = box.properties.last(where: { $0.type == type }) else { return sheet }
            return ValueExtractors.extractPx(said.data).map(Double.init)
        }
        let isList = tag == "ul" || tag == "ol"
        guard let left = px("PaddingLeft", isList ? 40 : 0), let right = px("PaddingRight"), let top = px("PaddingTop"),
              px("MarginLeft") == 0, px("MarginRight") == 0 else { return nil }
        return Wrapper(blocks: FlexboxApplier.sorted(inner), top: margin.top + top, across: left + right, collapses: top == 0)
    }

    private static let wrapping: Set<String> = ["MarginTop", "MarginRight", "MarginBottom", "MarginLeft",
                                                "PaddingTop", "PaddingRight", "PaddingBottom", "PaddingLeft"]

    /// The room before a column that the marks of its items need: three digits and a dot.
    static func markRoom(_ blocks: [IRComponent]) -> Double {
        blocks.contains { $0.meta?.sourceTag?.lowercased() == "li" } ? 40 : 0
    }

    /// The text declarations `child` is drawn with: its own, the browser's for a heading, those of its parent.
    static func used(_ child: IRComponent, handed: [IRProperty], fontPx: CGFloat) -> [IRProperty]? {
        let tag = child.meta?.sourceTag
        var own = child.properties
        let named = own.contains { $0.type == "FontSize" }
        guard let size = named ? UABlockMarginFontBasis.ownFontSizePx(own, inheritedPx: fontPx, sourceTag: tag)
            : fontPx * CGFloat(UAElementFontRule.sizeMultiplier(forTag: tag) ?? 1) else { return nil }
        own.removeAll { $0.type == "FontSize" }
        own.append(IRProperty(type: "FontSize", data: .object(["px": .double(Double(size))])))
        if UAElementFontRule.isBold(forTag: tag), !own.contains(where: { $0.type == "FontWeight" }) {
            own.append(IRProperty(type: "FontWeight", data: .double(700)))
        }
        return InheritedText.merge(own: own, inherited: handed)
    }

    /// Its margins above and below in px, the browser's where it names none; nil when one is not known.
    static func margins(_ child: IRComponent, fontPx: Double) -> (top: Double, bottom: Double)? {
        func side(_ types: Set<String>) -> Double? {
            guard let prop = child.properties.last(where: { types.contains($0.type) }) else {
                return Double(UABlockMarginFontBasis.uaBlockMarginEm(forTag: child.meta?.sourceTag) ?? 0) * fontPx
            }
            return ValueExtractors.extractPx(prop.data).map(Double.init)
        }
        guard let top = side(["MarginTop", "MarginBlockStart"]), let bottom = side(["MarginBottom", "MarginBlockEnd"]) else { return nil }
        return (top, bottom)
    }

    /// The collapsed margins between the blocks (CSS 2.1 §8.3.1); the first one keeps its own (§9.4.1), the last falls out.
    static func gaps(_ margins: [(top: Double, bottom: Double)]) -> [Double] {
        margins.indices.map { i in
            let above = i == 0 ? 0 : margins[i - 1].bottom, below = margins[i].top
            return max(above, below, 0) + min(above, below, 0)
        }
    }

    /// No balanced column is lower than an equal share of all the content, the margin `trail` under it too (css-multicol-1 §7.1).
    /// A forced break makes runs of their own: 0.
    static func equalShare(_ blocks: [Block], columns: Int, trail: Double) -> Double {
        var all = max(0, trail)
        for (i, block) in blocks.enumerated() {
            if (i > 0 && block.rules.before) || (i + 1 < blocks.count && block.rules.after) { return 0 }
            all += block.gap + Double(block.lines) * block.height
        }
        return all / Double(max(1, columns))
    }

    /// The bands of the lowest columns that hold everything, or of columns `limit` high.
    static func bands(_ blocks: [Block], columns: Int, limit: Double?, fillAuto: Bool, share: Double = 0) -> [Band]? {
        var lines: [(top: Double, bottom: Double, block: Int, at: Int)] = []
        var y = 0.0
        for (b, block) in blocks.enumerated() {
            y += block.gap
            for n in 0..<block.lines { lines.append((y, y + block.height, b, n)); y += block.height }
        }
        guard columns > 1, !lines.isEmpty else { return nil }
        // css-break-3 §3.1: a forced break ends the column.
        func forced(_ line: Int) -> Bool {
            let block = lines[line].block
            return lines[line].at == 0 && block > 0 && (blocks[block].rules.before || blocks[block - 1].rules.after)
        }
        func fill(_ height: Double) -> [Band]? {
            var out: [Band] = []
            var from = 0
            while from < lines.count {
                // The space over the first line stays, the one at a break is gone.
                let top = from == 0 ? 0 : lines[from].top
                var to = from
                while to < lines.count, lines[to].bottom - top <= height + 0.1, to == from || !forced(to) { to += 1 }
                guard to > from else { return nil }
                if to < lines.count, lines[to].at > 0 {
                    let count = blocks[lines[to].block].lines
                    // `orphans` lines stay together before the break and `widows` behind it, 2 each at first.
                    let rules = blocks[lines[to].block].rules
                    var at = min(lines[to].at, count - rules.widows)
                    if at < rules.orphans || rules.whole { at = 0 }
                    let back = to - lines[to].at + at
                    // A block that begins this column has to be cut somewhere.
                    if back > from { to = back }
                }
                out.append(Band(top: top, bottom: lines[to - 1].bottom))
                from = to
            }
            return out
        }
        if fillAuto { return limit.flatMap(fill) }
        let heights = lines.indices.flatMap { i in
            lines[i...].map { $0.bottom - (i == 0 ? 0 : lines[i].top) }
        }
        for height in Set(heights + [share]).sorted() where height >= share && height > 0 && height <= (limit ?? .infinity) + 0.1 {
            if let bands = fill(height), bands.count <= columns { return bands }
        }
        return limit.flatMap(fill)
    }

    /// The windows of those bands. The strip's offsets are not named: its blocks stand one under the other.
    static func plan(_ blocks: [Block], in box: MulticolCaptureBox, row: MulticolBreakRules.Row? = nil,
                     markRoomPx: Double = 0, trail: Double = 0) -> MulticolSlicePlan? {
        let share = equalShare(blocks, columns: box.used.count, trail: trail)
        guard let bands = bands(blocks, columns: box.used.count, limit: row?.height ?? box.heightPx,
                                fillAuto: row != nil || box.columns.fillAuto, share: share) else { return nil }
        // With `column-height` the columns go on in a next row (css-multicol-2 §5).
        let across = row?.gap == nil ? bands.count : box.used.count
        func down(_ i: Int) -> Double { Double(i / across) * ((row?.height ?? 0) + (row?.gap ?? 0)) }
        let step = box.used.widthPx + box.gapPx
        let windows = bands.enumerated().map { i, band in
            FragmentGeometry.Fragment(columnIndex: i,
                                      clipRect: CGRect(x: Double(i % across) * step, y: down(i), width: box.used.widthPx, height: band.bottom - band.top),
                                      translate: CGSize(width: Double(i % across) * step, height: down(i) - band.top))
        }
        let rows = row.map { down(bands.count - 1) + $0.height }
        let height = box.heightPx ?? rows ?? max(share, bands.map { $0.bottom - $0.top }.max() ?? 0)
        // Letters may reach a little over their line and their column.
        return MulticolSlicePlan(offsetsPx: [], windows: windows, blockSizePx: height, columnWidthPx: box.used.widthPx,
                                 inlineOverhangPx: box.gapPx / 2, startOverhangPx: markRoomPx, stacks: true)
    }
}
