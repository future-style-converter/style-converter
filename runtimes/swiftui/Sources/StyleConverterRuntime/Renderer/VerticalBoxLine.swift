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
        var text: String?
        var childKey: String?
    }

    /// Where each atom goes, and how big the lines are together.
    struct Placement: Equatable {
        var origins: [CGPoint] = []
        var size: CGSize = .zero
    }

    /// Declarations this line does not model; a container with one is refused.
    private static let refused: Set<String> = [
        "WhiteSpace", "WhiteSpaceCollapse", "TextWrap", "TextWrapMode", "LetterSpacing",
        "WordSpacing", "TextIndent", "TextCombineUpright", "ColumnCount", "ColumnWidth",
    ]

    /// The runs as atoms. White space collapses and is dropped at both ends.
    static func atoms(_ runs: [IRRun]) -> [Atom] {
        var out: [Atom] = []
        var space = false
        for run in runs {
            if let key = run.child {
                out.append(Atom(box: true, spaceBefore: space, childKey: key))
                space = false
                continue
            }
            var word = ""
            for ch in run.text ?? "" {
                let blank = ch == " " || ch == "\t" || ch == "\n" || ch == "\r" || ch == "\u{0C}"
                if !blank { word.append(ch); continue }
                if !word.isEmpty { out.append(Atom(spaceBefore: space, text: word)); word = ""; space = false }
                space = !out.isEmpty
            }
            if !word.isEmpty { out.append(Atom(spaceBefore: space, text: word)); space = false }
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
        guard let runs = component.meta?.runs, !runs.isEmpty, component.text?.isEmpty == false,
              let children = component.children, !children.isEmpty, component.pseudos == nil,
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
        let list = atoms(runs)
        // Every child is on the line exactly once, as a leaf inline block.
        guard list.filter(\.box).count == children.count, list.contains(where: { !$0.box }) else { return nil }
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
        let codes = list.map { $0.box ? ($0.spaceBefore ? "B" : "b") : ($0.spaceBefore ? "W" : "w") }.joined()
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
        return codes.map { Atom(box: $0 == "b" || $0 == "B", spaceBefore: $0 == "B" || $0 == "W") }
    }

    /// Greedy lines (CSS 2.1 §9.4.2). A line may break at white space and on
    /// either side of an inline block; white space at a line end takes no room.
    /// `rightToLeft`: the first line is the rightmost (`vertical-rl`).
    static func place(_ atoms: [Atom], sizes: [CGSize], space: CGFloat, limit: CGFloat?,
                      rightToLeft: Bool) -> Placement {
        var lines: [[Int]] = [[]]
        var tops = [CGFloat](repeating: 0, count: atoms.count)
        var cursor: CGFloat = 0
        var longest: CGFloat = 0
        for i in atoms.indices where i < sizes.count {
            let started = !(lines.last ?? []).isEmpty
            var gap = started && atoms[i].spaceBefore ? space : 0
            let breakable = atoms[i].spaceBefore || atoms[i].box || (i > 0 && atoms[i - 1].box)
            // Half a pixel of slack: each atom was measured to a whole pixel.
            if started, breakable, let limit, cursor + gap + sizes[i].height > limit + 0.5 {
                lines.append([])
                cursor = 0
                gap = 0
            }
            tops[i] = cursor + gap
            cursor = tops[i] + sizes[i].height
            longest = max(longest, cursor)
            lines[lines.count - 1].append(i)
        }
        // Each line is as thick as its thickest atom; the atoms share its centre.
        let thick = lines.map { line in line.map { sizes[$0].width }.max() ?? 0 }
        let width = thick.reduce(0, +)
        var origins = [CGPoint](repeating: .zero, count: atoms.count)
        var before: CGFloat = 0
        for (n, line) in lines.enumerated() {
            let left = rightToLeft ? width - before - thick[n] : before
            for i in line {
                origins[i] = CGPoint(x: (left + (thick[n] - sizes[i].width) / 2).rounded(), y: tops[i].rounded())
            }
            before += thick[n]
        }
        // A wrapped paragraph fills the available length (fit-content, css-sizing-3 §5.1).
        let height = lines.count > 1 ? max(longest, limit ?? 0) : longest
        return Placement(origins: origins, size: CGSize(width: width.rounded(), height: height.rounded()))
    }
}
