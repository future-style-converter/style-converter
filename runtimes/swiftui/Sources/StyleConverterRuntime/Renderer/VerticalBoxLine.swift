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
//  Scope, on purpose narrow: ltr, sideways glyphs, collapsing white space,
//  start alignment, leaf inline blocks. Everything else keeps its flow.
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
    /// names the children that are line breaks. Empty when the paragraph has
    /// an empty line (two breaks in a row, or one at the start): not modelled.
    static func atoms(_ runs: [IRRun], breaks: Set<String> = []) -> [Atom] {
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
                out.append(Atom(box: true, spaceBefore: space, breakBefore: forced, childKey: key))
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
        guard let text = component.text, !text.isEmpty else { return nil }
        let children = component.children ?? []
        let soft = text.contains(SoftHyphenPolicy.softHyphen)
        // A paragraph of text alone is a line here only for its soft hyphens:
        // the turned label breaks it at a letter of its own choice.
        let runs = children.isEmpty && soft ? [IRRun(text: text)] : component.meta?.runs ?? []
        guard !runs.isEmpty, soft || !children.isEmpty, component.pseudos == nil,
              // `hyphens: none` makes them no break opportunities (css-text-3 §5.3).
              !soft || !SoftHyphenPolicy.suppresses(keyword("Hyphens", effective)),
              component.meta?.decorations?.isEmpty != false,
              // A list item's marker is not on this line yet.
              component.meta?.sourceTag?.lowercased() != "li",
              let mode = WritingModeExtractor.extract(from: effective)?.mode,
              mode == .verticalRl || mode == .verticalLr,
              keyword("Direction", effective) != "RTL",
              !effective.contains(where: { refused.contains($0.type) }) else { return nil }
        let display = keyword("Display", component.properties)
        let align = TextAlignExtractor.extract(from: effective)?.alignment
        guard ["", "BLOCK", "FLOW_ROOT", "INLINE_BLOCK"].contains(display),
              align == nil || align == .leading else { return nil }
        let orientation = TextOrientationExtractor.extract(from: effective)?.value ?? .mixed
        let breaks = Set(children.filter(isLineBreak).flatMap { [$0.name, $0.id] })
        let list = atoms(runs, breaks: breaks)
        // Every child is on the line exactly once: a leaf inline block or a `<br>`.
        let lineBreaks = children.filter(isLineBreak).count
        guard list.filter(\.box).count + lineBreaks == children.count,
              list.contains(where: { !$0.box }) else { return nil }
        var parts: [IRComponent] = []
        for (i, atom) in list.enumerated() {
            if let key = atom.childKey {
                guard let child = children.first(where: { $0.name == key || $0.id == key }),
                      !parts.contains(where: { $0.id == child.id }), isLeafInlineBlock(child) else { return nil }
                parts.append(child)
            } else if let word = atom.text {
                // Upright glyphs advance differently (UprightLineMetrics).
                guard VerticalTextFlow.runOrientation(writingMode: mode, textOrientation: orientation,
                                                      text: word) != .upright else { return nil }
                parts.append(leaf(component, "\(wordMark)\(i)", word, hidden: false))
            }
        }
        let codes = list.map(code).joined()
        parts.append(leaf(component, "\(probeMark)0:\(codes)", "n n", hidden: true))
        parts.append(leaf(component, "\(probeMark)1", "nn", hidden: true))
        let old = component.meta
        // No `runs` and no `text`: the children are the whole content now.
        let meta = IRMeta(sourceTag: old?.sourceTag, role: old?.role, attrs: old?.attrs,
                          markerText: old?.markerText, lang: old?.lang)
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
        let codes = children[children.count - 2].id[range.upperBound...]
        guard codes.count == children.count - 2 else { return nil }
        return codes.map {
            Atom(box: $0 == "b" || $0 == "B" || $0 == "x", spaceBefore: $0 == "B" || $0 == "W",
                 breakBefore: $0 == "v" || $0 == "x", softBefore: $0 == "s", hyphen: $0 == "h")
        }
    }
}
