//
//  ColumnTextAmongBlocks.swift
//  StyleEngine/columns — wave 60, round 8.
//
//  Bare text in a container with columns. The text is an anonymous block (CSS 2.1 §9.2.1.1), so it runs down the columns
//  like the blocks around it, and a heading with `column-span: all` ends one row of columns and begins the next
//  (css-multicol-1 §6): the text before it and the text after it have columns of their own, balanced each.
//
//  The same for headings and paragraphs without bare text between them, when every one can be cut between its lines
//  (MulticolParagraphs): a spanning heading had the paragraph behind it in one column, or stood over the line above it.
//
//  Left alone: other blocks without bare text, a container with a height between blocks, one that discards what
//  overflows, vertical lines, and content that is not in the flow.
//
//  Twin: ColumnTextAmongBlocks.kt on Compose.
//

import Foundation

enum ColumnTextAmongBlocks {

    static func applied(_ root: IRComponent) -> IRComponent {
        guard let children = root.children, !children.isEmpty else { return root }
        return blocks(root.withChildren(children.map(applied)))
    }

    /// The declarations that make the columns; the rest of the box stays around them.
    private static func isColumns(_ type: String) -> Bool {
        (type.hasPrefix("Column") && type != "ColumnSpan") || type == "Orphans" || type == "Widows"
    }

    private static func word(_ c: IRComponent, _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(c.properties.last { $0.type == type }?.data))
    }

    private static let sized: Set<String> = ["Height", "BlockSize", "MaxHeight", "MaxBlockSize", "MinHeight", "MinBlockSize", "ColumnHeight", "ColumnWrap"]

    /// `box` with its bare text in blocks, or the same box.
    static func blocks(_ box: IRComponent) -> IRComponent {
        guard box.properties.contains(where: { $0.type == "ColumnCount" || $0.type == "ColumnWidth" }), box.pseudos == nil,
              let children = box.children, !children.isEmpty, ["", "HORIZONTAL_TB"].contains(word(box, "WritingMode")) else { return box }
        if box.meta?.runs == nil, box.text?.isEmpty != false { return paragraphs(box, children) }
        guard let runs = box.meta?.runs,
              runs.contains(where: { $0.text?.contains { !$0.isWhitespace } == true }) else { return box }
        let lang = box.meta?.lang
        // A sentence with line breaks is one paragraph too: the runs were set side by side as boxes.
        if children.allSatisfy(AnonymousLine.isBreak) {
            let whole = AnonymousLine.line(box, children: children, text: box.text, runs: runs, lang: lang)
            return box.withContent(text: nil, children: [whole], runs: nil)
        }
        guard !discards(box), children.contains(where: { word($0, "ColumnSpan") == "ALL" }), children.allSatisfy(TextAmongBlocks.isInFlowBlock),
              !box.properties.contains(where: { sized.contains($0.type) }) else { return box }
        var flow: [IRComponent] = [], left = children[...]
        for (i, run) in runs.enumerated() {
            if let key = run.child {
                guard let next = left.popFirst(), next.name == key || next.id == key else { return box }
                flow.append(next)
            } else if let text = run.text?.trimmingCharacters(in: .whitespacesAndNewlines), !text.isEmpty {
                let line = AnonymousLine.line(box, children: nil, text: text, runs: nil, lang: lang)
                flow.append(named(line, "\(box.id)#\(i)#line"))
            }
        }
        guard left.isEmpty else { return box }
        return rows(box, flow)
    }

    /// `continue: discard` ends the box at the first content that overflows its columns, spanning headings behind it included
    /// (css-overflow-4 §5.3). Only the one box of columns can count that (MulticolSpannerFlow): rows of their own would all be kept.
    private static func discards(_ box: IRComponent) -> Bool { word(box, "Continue") == "DISCARD" }

    /// The columns are balanced, so a box that is higher than its rows only has room left under them (css-multicol-1 §7.1).
    private static let tall: Set<String> = ["Height", "BlockSize", "MinHeight", "MinBlockSize"]

    /// Headings and paragraphs around a spanner.
    private static func paragraphs(_ box: IRComponent, _ children: [IRComponent]) -> IRComponent {
        let isSpanner = { (c: IRComponent) in word(c, "ColumnSpan") == "ALL" }
        let words = children.filter { !isSpanner($0) }
        // Wave 64: or boxes that stay whole, several in each row (MulticolWholeBoxes).
        let areWhole = children.split(whereSeparator: isSpanner).allSatisfy { MulticolWholeBoxes.areTextsAndWholeBoxes(Array($0)) }
        let areText = words.allSatisfy { MulticolParagraphs.isText($0) } && !MulticolBreakRules.holds(box, children)
        guard words.count < children.count, !words.isEmpty, areText || areWhole && !MulticolBreakRules.holds(box, []),
              children.allSatisfy(TextAmongBlocks.isInFlowBlock),
              word(box, "ColumnFill") != "AUTO", !discards(box),
              !box.properties.contains(where: { sized.subtracting(tall).contains($0.type) }) else { return box }
        return rows(box, children)
    }

    /// Is `c` a row of columns made here? One paragraph alone in it is cut, too.
    static func isRow(_ c: IRComponent) -> Bool { c.id.contains("#row") }

    /// Every spanner on its own, the parts between them in columns.
    private static func rows(_ box: IRComponent, _ flow: [IRComponent]) -> IRComponent {
        let columns = box.properties.filter { isColumns($0.type) }
        var rows: [IRComponent] = [], row: [IRComponent] = []
        func close() {
            guard let first = row.first else { return }
            // One paragraph alone is cut between its lines as it is.
            let only = row.count == 1 && first.text != nil && first.id.hasSuffix("#line") ? first.text : nil
            let group = AnonymousLine.line(box, children: only == nil ? row : nil, text: only, runs: nil, lang: box.meta?.lang)
            rows.append(named(group.withProperties(group.properties + columns), "\(box.id)#row\(rows.count)"))
            row = []
        }
        for part in flow {
            guard word(part, "ColumnSpan") == "ALL" else { row.append(part); continue }
            close()
            rows.append(part.withProperties(part.properties.filter { $0.type != "ColumnSpan" }))
        }
        close()
        return box.withContent(text: nil, children: rows, runs: nil).withProperties(box.properties.filter { !isColumns($0.type) })
    }

    private static func named(_ c: IRComponent, _ id: String) -> IRComponent {
        IRComponent(id: id, name: id, properties: c.properties, selectors: nil, media: nil, children: c.children, slot: nil,
                    text: c.text, pseudos: nil, meta: c.meta)
    }
}
