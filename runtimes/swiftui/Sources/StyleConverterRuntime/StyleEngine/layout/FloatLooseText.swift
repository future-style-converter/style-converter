//
//  FloatLooseText.swift
//  Wave 59 (lane L9) — the text a box holds itself, between or behind its floats:
//  `<div><img style="float:left"><nav style="float:right">…</nav>Loose <b>text</b></div>`.
//  A box with a row of floats drew all its text first, so a page header stood below the
//  words that follow it.
//
//  CSS 2.1 §9.2.1.1: such text stands in anonymous block boxes. Here it gets them, once, so
//  that the floats and the lines are the children of an ordinary block. §9.5: a float stands
//  at the top of the line it appears on, never below the text behind it. The runtime has no
//  lines beside a float: the text stands below the row, where a paragraph behind the floats
//  stands too. A float behind text goes up to the line of that text (§9.5.1 rules 5, 6, 8):
//  `<logo> Title <menu>` is one row as well.
//
//  Pure. Twin of the Compose FloatLooseText.kt.
//

import Foundation

enum FloatLooseText {

    /// Id suffix of an anonymous block that holds a piece of the text.
    static let mark = "#float-text"

    private enum Part { case text(String), box(IRComponent) }

    /// `box` with its own text in anonymous blocks, or nil when it holds no text behind a float.
    /// `effective` = its merged properties.
    static func rewrite(_ box: IRComponent, effective: [IRProperty]) -> IRComponent? {
        guard let children = box.children, let text = box.text, !TextAmongBlocks.isGap(text), box.pseudos == nil,
              children.contains(where: floats), isPlainBlock(box),
              ["", "HORIZONTAL_TB"].contains(keyword(effective, "WritingMode")) else { return nil }
        var parts: [Part] = []
        var used = Set<Int>()
        for run in box.meta?.runs ?? [] {
            if let text = run.text { parts.append(.text(text)); continue }
            guard let key = run.child, let i = children.firstIndex(where: { $0.name == key || $0.id == key }),
                  used.insert(i).inserted else { continue }
            parts.append(.box(children[i]))
        }
        // The place of a child the runs do not name is unknown.
        guard used.count == children.count else { return nil }
        let behind = parts.drop { if case .box(let child) = $0 { return !floats(child) } else { return true } }
        let holdsText = behind.contains { if case .text(let text) = $0 { return !TextAmongBlocks.isGap(text) } else { return false } }
        guard holdsText else { return nil }
        let kids = rebuilt(box, parts, spaces: TextAmongBlocks.preservesSpaces(effective))
        // No `runs` and no `text`: the children are the whole content now.
        let meta = box.meta?.with { ($0.runs, $0.textStyles) = (nil, nil) }
        return IRComponent(id: box.id, name: box.name, properties: box.properties, selectors: box.selectors,
                           media: box.media, children: kids, slot: box.slot, text: nil, pseudos: nil,
                           meta: meta, variables: box.variables)
    }

    private static func rebuilt(_ box: IRComponent, _ parts: [Part], spaces: Bool) -> [IRComponent] {
        var out: [IRComponent] = []
        var line: [Part] = []                                                      // one inline run
        var later: [IRComponent] = []                                              // absolute boxes on that line
        var opened = 0
        func flush() {
            let shown = line.contains { if case .text(let t) = $0 { return spaces || !TextAmongBlocks.isGap(t) } else { return false } }
            if shown {
                out.append(block(box, line, opened, first: out.allSatisfy(floats), spaces: spaces))
                opened += 1
            } else {
                for case .box(let child) in line { out.append(child) }
            }
            out += later
            line = []
            later = []
        }
        for part in parts {
            switch part {
            case .text(let text):
                if case .text(let before)? = line.last {
                    let next = !spaces && before.hasSuffix(" ") ? String(text.drop { $0 == " " }) : text
                    line[line.count - 1] = .text(before + next)
                } else { line.append(part) }
            case .box(let child):
                let clears = FloatMixedRow.clearing(child) != .none && out.contains(where: floats)
                if floats(child), !clears, !line.isEmpty {
                    // Up to the top of the line, which stays whole; a float that clears an earlier one stays behind it.
                    out.append(child)
                } else if !line.isEmpty, ["ABSOLUTE", "FIXED"].contains(keyword(child.properties, "Position")) {
                    later.append(child)
                } else if !floats(child), isInline(child) {
                    line.append(part)
                } else {
                    flush()
                    out.append(child)
                }
            }
        }
        flush()
        return out
    }

    /// The anonymous block around `line`. `text-indent` is for the first line of the box only (css-text-3 §7.1).
    private static func block(_ box: IRComponent, _ line: [Part], _ index: Int, first: Bool, spaces: Bool) -> IRComponent {
        var parts = line
        let gap = CharacterSet(charactersIn: " \n\t\r")
        if !spaces, case .text(let text) = parts[0] {
            parts[0] = .text(String(text.drop { $0 == " " || $0 == "\n" || $0 == "\t" || $0 == "\r" }))
        }
        if !spaces, case .text(let text) = parts[parts.count - 1] {
            // Only the end: a letter keeps the spaces before it.
            let marked = ("|" + text).trimmingCharacters(in: gap)
            parts[parts.count - 1] = .text(String(marked.dropFirst()))
        }
        var text = "", kids: [IRComponent] = [], runs: [IRRun] = []
        for part in parts {
            switch part {
            case .text(let piece):
                text += piece
                if !piece.isEmpty { runs.append(IRRun(text: piece, child: nil)) }
            case .box(let child):
                kids.append(child)
                runs.append(IRRun(text: nil, child: child.name))
            }
        }
        var meta: IRMeta?
        if !kids.isEmpty || box.meta?.lang != nil { meta = IRMeta(lang: box.meta?.lang, runs: kids.isEmpty ? nil : runs) }
        if text == box.text { meta = TextRanges.taken(meta, from: box) }
        let none = IRProperty(type: "TextIndent", data: .object(["type": .string("length"), "px": .double(0)]))
        let suffix = "\(mark)\(index)"
        return IRComponent(id: box.id + suffix, name: box.name + suffix, properties: first ? [] : [none],
                           selectors: nil, media: nil, children: kids.isEmpty ? nil : kids, slot: nil,
                           text: text, pseudos: nil, meta: meta).made
    }

    /// A block container of its own lines: no flex or grid box, no columns, no text cut off at its end.
    private static func isPlainBlock(_ box: IRComponent) -> Bool {
        let blocks: Set<String> = ["", "BLOCK", "FLOW_ROOT", "LIST_ITEM", "TABLE_CELL", "INLINE_BLOCK"]
        let others: Set<String> = ["ColumnCount", "ColumnWidth", "TextOverflow", "LineClamp", "MaxLines"]
        return blocks.contains(keyword(box.properties, "Display")) && !InlineTagShrinkToFit.isInlineLevel(box)
            && !box.properties.contains { others.contains($0.type) }
    }

    private static func isInline(_ child: IRComponent) -> Bool {
        if InlineTagShrinkToFit.isInlineLevel(child) || keyword(child.properties, "Display") == "INLINE_BLOCK" { return true }
        let breaks = child.meta?.sourceTag == "br" || child.meta?.role == "line-break"
        return breaks && !child.properties.contains { $0.type == "Clear" }
    }

    private static func floats(_ child: IRComponent) -> Bool {
        !["", "NONE"].contains(keyword(child.properties, "Float"))
    }

    private static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
