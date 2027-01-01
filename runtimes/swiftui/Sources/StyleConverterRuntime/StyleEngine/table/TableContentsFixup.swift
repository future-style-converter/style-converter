//
//  TableContentsFixup.swift
//  Wave 58 (lane L7, U6) — what stands inside a table without being a part of it.
//
//   - `display: contents` parts have no box (css-display-3 §2.5): their children
//     stand in the table. Two such rows leave their cells in ONE anonymous row
//     (css-display/display-contents-tr-001 drew "PA" above "SS"), and the text of
//     such cells is one anonymous cell.
//   - Blocks in a row that follow each other share ONE anonymous cell (CSS 2.1 §17.2.1).
//   - Text written directly in a `display: table` box is the content of an anonymous
//     cell (CSS 2.1 §17.2.1).
//   - `column-count` and `column-width` do not apply to a table (css-multicol-1 §3).
//   - `overflow: auto` and `scroll` do nothing on a table (CSS 2.1 errata s-11-1-1b;
//     Blink's StyleAdjuster keeps `hidden` and `clip` only); -003 and -004 cut their square.
//   - A percentage `top` or `bottom` of a relative row is 0 in a table of automatic height
//     (CSS 2.1 §9.4.3); css-position/position-relative-008 moved 100 px.
//
//  Twin of the Compose TableContentsFixup.kt.
//

import Foundation

enum TableContentsFixup {

    /// `table` with complete rows and cells, or nil when nothing is missing (nearly always).
    static func resolve(_ table: IRComponent) -> IRComponent? {
        guard role(table) == .table else { return nil }
        let kids = table.children ?? []
        let cleaned = withoutInapplicable(table)
        let flat = cleaned ?? table
        if kids.isEmpty, hasText(table), table.meta?.runs == nil, table.pseudos == nil {
            // What is said about the text goes with it: its bold words, its lines (also one under
            // the whole text, which TextRanges.taken would leave here), its language.
            let ofText = table.meta.map { IRMeta(decorations: $0.decorations, lang: $0.lang, textStyles: $0.textStyles) }
            let ofTable = table.meta.map {
                IRMeta(sourceTag: $0.sourceTag, role: $0.role, attrs: $0.attrs, markerText: $0.markerText, lang: $0.lang)
            }
            // With them goes how they look, or the table hands the same line down a second time.
            let lines = table.meta?.decorations == nil ? [] : flat.properties.filter { $0.type.hasPrefix("TextDecoration") }
            let own = lines.isEmpty ? flat.properties : flat.properties.filter { !$0.type.hasPrefix("TextDecoration") }
            let bare = anonymous(table, "#cell", "TABLE_CELL", nil, text: table.text, meta: ofText)
            let row = anonymous(table, "#row", "TABLE_ROW", [bare.withProperties(bare.properties + lines)])
            return IRComponent(id: table.id, name: table.name, properties: own,
                               selectors: table.selectors, media: table.media, children: [row], slot: table.slot,
                               text: nil, pseudos: nil, meta: ofTable, variables: table.variables)
        }
        // `<td>`s without a row: ContentsUnboxing took it away (no HTML parser leaves one there).
        // Cells by `display` alone keep their path: a row as high as the highest of them is not
        // modelled for percentage heights (percentage-sizing-of-table-cell-children-006).
        let loose = kids.filter { role($0) == .cell && ["td", "th"].contains($0.meta?.sourceTag ?? "") }.count > 1
        guard loose || holdsContents(kids) else { return cleaned }
        let column = columnWidth(kids)
        let rows = spliced(kids).map { role($0) == .row ? rowOf($0, column) : $0 }
        // A part this file does not model stayed: leave the whole table to its old path.
        guard !holdsContents(rows) else { return cleaned }
        return CollapsedTableBands.withRows(flat.with(properties: flat.properties, children: rows))
    }

    /// Nil when the table and its rows declare nothing of the kind.
    private static func withoutInapplicable(_ table: IRComponent) -> IRComponent? {
        let kids = table.children ?? []
        let moved = !table.properties.contains { $0.type == "Height" } && kids.contains(where: hasPercentOffset)
        guard moved || table.properties.contains(where: isInapplicable) else { return nil }
        let own = table.properties.filter { !isInapplicable($0) }
        return table.with(properties: own, children: moved ? kids.map(withoutPercentOffset) : table.children)
    }

    private static func isInapplicable(_ p: IRProperty) -> Bool {
        switch p.type {
        case "ColumnCount", "ColumnWidth": return true
        case "OverflowX", "OverflowY":
            return ["AUTO", "SCROLL"].contains(ValueExtractors.normalize(ValueExtractors.extractKeyword(p.data)))
        default: return false
        }
    }

    /// `top: 100%` is a bare number on the wire, a length `{px}`.
    private static func isPercentOffset(_ p: IRProperty) -> Bool {
        (p.type == "Top" || p.type == "Bottom") && PercentInsetResolve.percentOf(p.data) != nil
    }

    /// An absolute part takes the percentage of the finished containing block (CSS 2.1 §9.3.2): it stays.
    private static func isMoved(_ c: IRComponent) -> Bool {
        let position = c.properties.last(where: { $0.type == "Position" })?.data
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(position)) == "RELATIVE"
            && c.properties.contains(where: isPercentOffset)
    }

    private static func hasPercentOffset(_ c: IRComponent) -> Bool {
        guard role(c) == .row || role(c) == .rowGroup else { return false }
        return isMoved(c) || (c.children ?? []).contains(where: hasPercentOffset)
    }

    private static func withoutPercentOffset(_ c: IRComponent) -> IRComponent {
        guard hasPercentOffset(c) else { return c }
        let own = isMoved(c) ? c.properties.filter { !isPercentOffset($0) } : c.properties
        return c.with(properties: own, children: c.children?.map(withoutPercentOffset))
    }

    private static func holdsContents(_ boxes: [IRComponent]) -> Bool {
        boxes.contains { box in
            // A row with a child that is no cell lacks one as well.
            isContents(box) || (role(box) == .row && (box.children ?? []).contains { isContents($0) || isBlock($0) })
        }
    }

    /// §17.2.1 rule 1: text of `contents` cells that follow each other becomes one
    /// anonymous cell, and so do blocks that follow each other (their margins collapse).
    private static func rowOf(_ row: IRComponent, _ column: Double) -> IRComponent {
        var out: [IRComponent] = []
        var text = ""
        // The bold words and ranged lines of the joined texts.
        var ranges: IRMeta?
        var blocks: [IRComponent] = []
        func close() {
            if !text.isEmpty { out.append(anonymous(row, "#cell\(out.count)", "TABLE_CELL", nil, text: text, meta: ranges)) }
            if !blocks.isEmpty { out.append(anonymous(row, "#cell\(out.count)", "TABLE_CELL", oneMargin(row, blocks, column) ?? blocks)) }
            text = ""
            ranges = nil
            blocks = []
        }
        for kid in spliced(row.children ?? []) {
            let isText = isContents(kid) && hasNoOwnStyle(kid) && (kid.children ?? []).isEmpty && kid.pseudos == nil
            if isText {
                if !blocks.isEmpty { close() }
                ranges = TextRanges.joined(ranges, TextRanges.moved(TextRanges.taken(from: kid), behind: text))
                text += kid.text ?? ""
            } else if isBlock(kid) {
                if !text.isEmpty { close() }
                blocks.append(kid)
            } else {
                close()
                out.append(kid)
            }
        }
        close()
        return row.with(properties: row.properties, children: out)
    }

    /// `boxes` with every `contents` box that only holds boxes replaced by them.
    private static func spliced(_ boxes: [IRComponent]) -> [IRComponent] {
        boxes.flatMap { box -> [IRComponent] in
            guard isContents(box), hasNoOwnStyle(box), !hasText(box), box.pseudos == nil,
                  let kids = box.children, !kids.isEmpty else { return [box] }
            return spliced(kids)
        }
    }

    /// Declarations of a box that end with the box; an inherited one would be lost with it.
    private static let notInherited = ["Display", "Padding", "Margin", "BackgroundColor", "BorderTop", "BorderRight",
                                       "BorderBottom", "BorderLeft", "Width", "Height", "Position", "BoxSizing", "Overflow"]

    private static func hasNoOwnStyle(_ c: IRComponent) -> Bool {
        c.properties.allSatisfy { p in notInherited.contains { p.type.hasPrefix($0) } }
    }

    private static func hasText(_ c: IRComponent) -> Bool { !(c.text ?? "").allSatisfy(\.isWhitespace) }

    private static func role(_ c: IRComponent) -> TableBoxTree.Role {
        TableBoxTree.roleOf(c.properties, sourceTag: c.meta?.sourceTag)
    }

    private static func isContents(_ c: IRComponent) -> Bool { display(c) == "CONTENTS" }

    private static func display(_ c: IRComponent) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(c.properties.last(where: { $0.type == "Display" })?.data))
    }

    /// Blocks with nothing in them have one margin between them, the largest (CSS 2.1 §8.3.1):
    /// one box of that height. Nil when a block has content, paint or another length.
    private static func oneMargin(_ row: IRComponent, _ blocks: [IRComponent], _ column: Double) -> [IRComponent]? {
        let all = blocks.flatMap(nested)
        guard all.allSatisfy(isEmptyBlock) else { return nil }
        var margin = 0.0
        for b in all {
            guard let top = px(b, "MarginTop"), let bottom = px(b, "MarginBottom") else { return nil }
            margin = max(margin, top, bottom)
        }
        var width = column
        for b in blocks {
            guard let own = px(b, "Width") else { return nil }
            width = max(width, own)
        }
        func size(_ type: String, _ px: Double) -> IRProperty {
            IRProperty(type: type, data: .object(["type": .string("length"), "px": .double(px)]))
        }
        let box = anonymous(row, "#margin", "BLOCK", nil)
        let sizes = [size("Width", width), size("Height", margin)]
        return [box.with(properties: box.properties + sizes, children: nil)]
    }

    /// The widest block of a table with one column of loose blocks: every row is that wide. 0: not known.
    private static func columnWidth(_ rows: [IRComponent]) -> Double {
        let blocks = rows.flatMap { $0.children ?? [] }
        guard rows.allSatisfy({ role($0) == .row }), blocks.allSatisfy(isBlock) else { return 0 }
        return blocks.compactMap { px($0, "Width") }.max() ?? 0
    }

    private static let emptyBlock: Set<String> = ["Display", "Width", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft"]

    /// Nothing in `b` itself: an `<img>` or an `<input>` has content without a text, and a rule may bring some.
    private static func isEmptyBlock(_ b: IRComponent) -> Bool {
        guard plainTags.contains(b.meta?.sourceTag?.lowercased() ?? ""), ["", "BLOCK"].contains(display(b)) else { return false }
        guard (b.selectors ?? []).isEmpty, (b.media ?? []).isEmpty else { return false }
        guard !hasText(b), b.meta?.runs == nil, b.pseudos == nil, b.meta?.markerText == nil else { return false }
        return b.properties.allSatisfy { emptyBlock.contains($0.type) }
    }

    /// Elements without a content of their own ("": a `<div>`, the wire leaves it out).
    private static let plainTags: Set<String> = ["", "div", "p"]

    private static func nested(_ b: IRComponent) -> [IRComponent] { [b] + (b.children ?? []).flatMap(nested) }

    /// A declared length in px, 0 when absent, nil for a negative one or anything else.
    private static func px(_ b: IRComponent, _ type: String) -> Double? {
        guard let data = b.properties.last(where: { $0.type == type })?.data else { return 0 }
        guard let px = ValueExtractors.extractPx(data), px >= 0 else { return nil }
        return Double(px)
    }

    /// A plain block in flow. Wave 60: whatever the tag, when it declares
    /// `display: block` (`<td style="display: block">`, §17.2.1).
    private static func isBlock(_ c: IRComponent) -> Bool {
        role(c) == .none && ["", "BLOCK"].contains(display(c))
            && (plainTags.contains(c.meta?.sourceTag?.lowercased() ?? "") || display(c) == "BLOCK")
            && !c.properties.contains { $0.type == "Position" || $0.type == "Float" }
    }

    /// One generated box: no tag, no role.
    private static func anonymous(_ parent: IRComponent, _ suffix: String, _ display: String,
                                  _ kids: [IRComponent]?, text: String? = nil, meta: IRMeta? = nil) -> IRComponent {
        IRComponent(id: parent.id + suffix, name: parent.name + suffix,
                    properties: [IRProperty(type: "Display", data: .string(display))],
                    selectors: nil, media: nil, children: kids, slot: nil,
                    text: text, pseudos: nil, meta: meta).made
    }
}
