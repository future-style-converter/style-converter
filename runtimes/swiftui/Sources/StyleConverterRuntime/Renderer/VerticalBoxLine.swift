//
//  VerticalBoxLine.swift
//  Renderer — wave 58 (lane L5, U1): a vertical line made of boxes.
//
//  Words and inline blocks of one paragraph follow each other along the INLINE
//  axis, which runs down in `vertical-rl`/`-lr`, and wrap at the available
//  inline size into lines that stack along the block axis
//  (css-writing-modes-4 §6, §7.3.1; CSS 2.1 §9.4.2). The runtime had no such
//  line: text with an inline block went through the horizontal fold or the
//  block stack, so the green box of css-writing-modes/available-size-001 stood
//  under the text instead of at the head of the second line.
//
//  How: the container is rewritten once. Every word becomes an anonymous text
//  leaf, the inline blocks stay, and two hidden probes ("n n" and "nn") follow
//  whose length difference is the advance of one space in the used font.
//  `VerticalBoxLineLayout` then breaks and places them with `place`.
//
//  Wave 59 (lane L5, U1): a word of shapes ("▸") is an atom too. It stands
//  upright between sideways words, which one turned label cannot draw. And in
//  `direction: rtl` the line starts at the bottom (VerticalLineBidi). (U2) So is
//  an upright span between sideways words (UprightSpans), and the lines may stand
//  at their end (`text-align: right | end`).
//
//  Scope, on purpose narrow: sideways glyphs, shapes and upright spans,
//  collapsing white space, no centring, leaf inline blocks. Everything else keeps its flow.
//  Compose twin: core/renderer/VerticalBoxLine.kt.
//

import SwiftUI

enum VerticalBoxLine {

    /// Id suffix of an anonymous word leaf.
    static let wordMark = "#vline-word"
    /// Id suffix of the probes; the first one also carries the atom codes.
    static let probeMark = "#vline-probe"

    /// One thing on the line: a word or an inline block.
    struct Atom: Equatable {
        var box = false
        /// Collapsed white space stands before it.
        var spaceBefore = false
        /// A forced line break (`<br>`) stands before it.
        var breakBefore = false
        /// A soft hyphen stands before it: the word may break here, and the
        /// `hyphen` atom before it then shows (css-text-3 §5.3).
        var softBefore = false
        var hyphen = false
        var text: String?
        var childKey: String?
        /// Nil when the lines start at the top; when they stand at the bottom,
        /// whether the atom belongs to a left-to-right run
        /// (VerticalLineBidi.resolve; in an ltr paragraph all of them do).
        var leftToRight: Bool?
    }

    /// Where each atom goes, and how big the lines are together.
    struct Placement: Equatable {
        var origins: [CGPoint] = []
        var size: CGSize = .zero
        /// Hyphens at which no line broke.
        var hidden: Set<Int> = []
    }

    /// Declarations this line does not model; a container with one is refused.
    private static let refused: Set<String> = [
        "WhiteSpace", "WhiteSpaceCollapse", "TextWrap", "TextWrapMode", "LetterSpacing",
        "WordSpacing", "TextIndent", "TextCombineUpright", "ColumnCount", "ColumnWidth",
        "HyphenateCharacter",
    ]

    /// What a word broken at a soft hyphen shows (css-text-4 §5.3, `auto`).
    private static let hyphenText = AutoHyphenation.defaultHyphenCharacter

    /// The runs as atoms. White space collapses and is dropped at the ends of
    /// the paragraph and around a forced break (css-text-3 §4.1.2). `breaks`
    /// names the children that are line breaks, `spans` those that are words of
    /// another orientation, with their text. Empty when the paragraph has
    /// an empty line (two breaks in a row, or one at the start): not modelled.
    static func atoms(_ runs: [IRRun], breaks: Set<String> = [], spans: [String: String] = [:]) -> [Atom] {
        var out: [Atom] = []
        var space = false
        var forced = false
        // One word, cut at its soft hyphens; each cut carries the hyphen it may show.
        func add(_ word: String) {
            for (n, piece) in word.split(separator: SoftHyphenPolicy.softHyphen).enumerated() {
                if n > 0 {
                    out.append(Atom(hyphen: true, text: hyphenText))
                    out.append(Atom(softBefore: true, text: String(piece)))
                } else {
                    out.append(Atom(spaceBefore: space, breakBefore: forced, text: String(piece)))
                }
            }
        }
        for run in runs {
            if let key = run.child, breaks.contains(key) {
                if forced || out.isEmpty { return [] }
                forced = true
                space = false
                continue
            }
            if let key = run.child {
                let word = spans[key]?.trimmingCharacters(in: .whitespacesAndNewlines)
                out.append(Atom(box: word == nil, spaceBefore: space, breakBefore: forced, text: word, childKey: key))
                space = false
                forced = false
                continue
            }
            var word = ""
            for ch in run.text ?? "" {
                let blank = ch == " " || ch == "\t" || ch == "\n" || ch == "\r" || ch == "\u{0C}"
                if !blank { word.append(ch); continue }
                if !word.isEmpty {
                    add(word)
                    word = ""
                    forced = false
                }
                space = !out.isEmpty && !forced
            }
            if !word.isEmpty {
                add(word)
                space = false
                forced = false
            }
        }
        return out
    }

    /// The last keyword of `type`, upper case; empty when absent.
    private static func keyword(_ type: String, _ properties: [IRProperty]) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }

    /// `component` with its inline content as children, or nil when it is not
    /// a covered line. `effective` = its merged properties.
    static func rewrite(_ component: IRComponent, effective: [IRProperty]) -> IRComponent? {
        // A word of a line is drawn as text: a shape would be taken apart without end.
        guard let text = component.text, !text.isEmpty, !component.id.contains(wordMark) else { return nil }
        // Wave 60: `text-combine-upright` (CombinedUpright).
        let combined = Set((component.children ?? []).filter(CombinedUpright.isMember).map(\.id))
        let children = (component.children ?? []).map { combined.contains($0.id) ? CombinedUpright.square($0, line: effective) : $0 }
        let soft = text.contains(SoftHyphenPolicy.softHyphen)
        let shapes = text.unicodeScalars.contains(where: VerticalTextFlow.isShape)
        // A paragraph of text alone is a line here only for its soft hyphens
        // (the turned label breaks it at a letter of its own choice) and its shapes.
        let alone = children.isEmpty && (soft || shapes)
        let runs = alone ? [IRRun(text: text)] : component.meta?.runs ?? []
        let rtl = keyword("Direction", effective) == "RTL"
        guard !runs.isEmpty, alone || !children.isEmpty, component.pseudos == nil, !(rtl && soft),
              // `hyphens: none` makes them no break opportunities (css-text-3 §5.3).
              !soft || !SoftHyphenPolicy.suppresses(keyword("Hyphens", effective)),
              component.meta?.decorations?.isEmpty != false,
              // A list item's marker is not on this line yet.
              component.meta?.sourceTag?.lowercased() != "li",
              let mode = WritingModeExtractor.extract(from: effective)?.mode,
              mode == .verticalRl || mode == .verticalLr,
              !effective.contains(where: { refused.contains($0.type) }) else { return nil }
        let display = keyword("Display", component.properties)
        // `right` is the end of the line in ltr and its start in rtl.
        let align = keyword("TextAlign", effective)
        let starts: Set<String> = rtl ? ["", "START", "RIGHT"] : ["", "START", "LEFT"]
        let atEnd = !rtl && (align == "RIGHT" || align == "END")
        guard ["", "BLOCK", "FLOW_ROOT", "INLINE_BLOCK"].contains(display),
              starts.contains(align) || (atEnd && !soft) else { return nil }
        let orientation = TextOrientationExtractor.extract(from: effective)?.value ?? .mixed
        let breaks = Set(children.filter(isLineBreak).flatMap { [$0.name, $0.id] })
        var spans: [String: String] = [:]
        for span in children where UprightSpans.isSpan(span) {
            spans[span.name] = span.text
            spans[span.id] = span.text
        }
        let list = atoms(runs, breaks: breaks, spans: spans)
        // Every child is on the line exactly once: a leaf inline block, a span or a `<br>`.
        let lineBreaks = children.filter(isLineBreak).count
        guard list.filter({ $0.childKey != nil }).count + lineBreaks == children.count,
              list.contains(where: { !$0.box }) else { return nil }
        var order = ""
        if rtl {
            // A box is a neutral for the words around it (css-writing-modes-4 §2.4);
            // upright letters are left-to-right whatever they are (§5.1).
            let kinds = list.map { atom -> VerticalLineBidi.Kind? in
                if atom.box { return .neutral }
                return atom.childKey != nil ? .left : VerticalLineBidi.kind(atom.text ?? "")
            }
            guard !kinds.contains(where: { $0 == nil }) else { return nil }
            order = ":" + VerticalLineBidi.resolve(kinds.compactMap { $0 }).map { $0 ? "l" : "r" }.joined()
        } else if atEnd {
            order = ":" + String(repeating: "l", count: list.count)
        }
        var parts: [IRComponent] = []
        for (i, atom) in list.enumerated() {
            if let key = atom.childKey, !atom.box {
                guard let span = children.first(where: { $0.name == key || $0.id == key }) else { return nil }
                let word = leaf(component, "\(wordMark)\(i)", atom.text ?? "", hidden: false)
                parts.append(word.withProperties(span.properties))
            } else if let key = atom.childKey {
                guard let child = children.first(where: { $0.name == key || $0.id == key }),
                      !parts.contains(where: { $0.id == child.id }), isLeafInlineBlock(child) || combined.contains(child.id) else { return nil }
                parts.append(child)
            } else if let word = atom.text {
                // Of the upright glyphs only the shapes are known here: they
                // advance by the em box of the line's own font (UprightLineMetrics).
                let shape = word.unicodeScalars.allSatisfy(VerticalTextFlow.isShape)
                let turn = VerticalTextFlow.runOrientation(writingMode: mode, textOrientation: orientation, text: word)
                if turn == .upright && !shape && combined.isEmpty { return nil }
                if turn == .mixed && shapes { return nil }
                parts.append(leaf(component, "\(wordMark)\(i)", word, hidden: false))
            }
        }
        let codes = list.map(code).joined() + order
        parts.append(leaf(component, "\(probeMark)0:\(codes)", "n n", hidden: true))
        parts.append(leaf(component, "\(probeMark)1", "nn", hidden: true))
        // No `runs` and no `text`: the children are the whole content now.
        let meta = component.meta?.with { ($0.runs, $0.textStyles) = (nil, nil) }
        return IRComponent(id: component.id, name: component.name, properties: component.properties,
                           selectors: component.selectors, media: component.media, children: parts,
                           slot: component.slot, text: nil, pseudos: nil, meta: meta,
                           variables: component.variables)
    }

    /// One letter per atom: word or box, upper case after white space, `v`/`x`
    /// after a forced break, `s` after a soft hyphen, `h` for its hyphen.
    private static func code(_ atom: Atom) -> String {
        if atom.hyphen { return "h" }
        if atom.softBefore { return "s" }
        if atom.breakBefore { return atom.box ? "x" : "v" }
        if atom.box { return atom.spaceBefore ? "B" : "b" }
        return atom.spaceBefore ? "W" : "w"
    }

    /// A `<br>`: the extractor writes it as an empty child with this role.
    private static func isLineBreak(_ child: IRComponent) -> Bool {
        child.meta?.role == "line-break" && child.children?.isEmpty != false && child.text?.isEmpty != false
    }

    private static func isLeafInlineBlock(_ child: IRComponent) -> Bool {
        let own = child.properties
        return child.children?.isEmpty != false && keyword("Display", own) == "INLINE_BLOCK"
            && !own.contains(where: { ["Position", "Float", "WritingMode", "VerticalAlign"].contains($0.type) })
    }

    private static func leaf(_ host: IRComponent, _ suffix: String, _ text: String, hidden: Bool) -> IRComponent {
        // A probe is measured, never seen.
        let own = hidden ? [IRProperty(type: "Visibility", data: .string("HIDDEN"))] : []
        return IRComponent(id: host.id + suffix, name: host.name + suffix, properties: own, selectors: nil,
                           media: nil, children: nil, slot: nil, text: text, pseudos: nil, meta: nil)
    }

    /// The atoms of a rewritten container (probes excluded), or nil for any other.
    static func plan(_ component: IRComponent) -> [Atom]? {
        guard let children = component.children, children.count >= 3,
              let range = children[children.count - 2].id.range(of: "\(probeMark)0:") else { return nil }
        let parts = children[children.count - 2].id[range.upperBound...].split(separator: ":")
        guard let codes = parts.first, codes.count == children.count - 2 else { return nil }
        var atoms = codes.map {
            Atom(box: $0 == "b" || $0 == "B" || $0 == "x", spaceBefore: $0 == "B" || $0 == "W",
                 breakBefore: $0 == "v" || $0 == "x", softBefore: $0 == "s", hyphen: $0 == "h")
        }
        guard parts.count == 2, parts[1].count == atoms.count else { return atoms }
        for (i, side) in parts[1].enumerated() { atoms[i].leftToRight = side == "l" }
        return atoms
    }
}
