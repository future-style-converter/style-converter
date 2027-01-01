//
//  AnonymousLine.swift
//  Models — wave 60 (lone-or-textless-inline-content-has-no-line,
//  links-in-sentence-taken-as-atom-row).
//
//  Inline elements in a block that has no text of its own: `<li><a>Home</a></li>`,
//  `<h2><a>…</a></h2>`, `<td><code>x</code></td>`. The wire sends `meta.runs` only
//  for a block with text, so nothing said that the children are one line: each
//  was drawn as a block, without the block's `text-align`, its line height, a
//  space between two of them, or the bold of a heading around a link.
//
//  Two steps on the composed tree, both only for members the paragraph fold can
//  take (text in a phrase tag):
//   1. all children are such members: the block gets the runs it would have had,
//      the children in order with a space where the source has one (`ws-after`);
//   2. they stand among block-level children: every group is put into an
//      anonymous block box (CSS 2.1 §9.2.1.1) with those runs.
//
//  A block with text of its own, phrase members AND blocks (`You are <strong>£6.50
//  </strong> away <div>…</div>`) is cut the same way: AnonymousLineCut.swift.
//
//  Left alone, as before: a flex or grid container (its children are items),
//  children with a pseudo-element, a float or a position, inline-blocks, images
//  and controls (InlineAtomBlockLayout), and any group the fold refuses.
//
//  Twin: core/ir/AnonymousLine.kt on Compose.
//

import Foundation

enum AnonymousLine {

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, inherited: []) }

    private static func walk(_ box: IRComponent, inherited: [IRProperty]) -> IRComponent {
        guard let children = box.children, !children.isEmpty else { return box }
        let merged = InheritedText.merge(own: box.properties, inherited: inherited)
        let down = InheritedText.inheritable(from: merged)
        let out = box.withChildren(children.map { walk($0, inherited: down) })
        if let cut = AnonymousLineCut.cut(out, inherited: down) { return cut }
        guard takesLines(out), !isChain(out), !isVertical(merged) else { return out }
        return withLines(out, merged: merged, inherited: down)
    }

    /// Children laid out in lines: any container but a flex, grid or table one.
    private static func takesLines(_ box: IRComponent) -> Bool {
        guard box.meta?.runs?.isEmpty != false, (box.text ?? "").allSatisfy(\.isWhitespace) else { return false }
        guard let display = MarginCollapse.rawDisplayKeyword(box) else { return true }
        return ["BLOCK", "INLINE", "INLINE_BLOCK", "LIST_ITEM", "FLOW_ROOT", "TABLE_CELL", "TABLE_CAPTION"].contains(display)
    }

    /// An inline wrapper around one box, which MemberChain draws as that box; it knows no runs.
    private static func isChain(_ box: IRComponent) -> Bool {
        guard InlineSpanRing.styledMemberTags.contains(box.meta?.sourceTag?.lowercased() ?? "") else { return false }
        if case .merged = MemberChain.unwrap(box) { return true }
        return false
    }

    /// The vertical lines have their own path (VerticalTextFlow).
    private static func isVertical(_ properties: [IRProperty]) -> Bool {
        guard let mode = properties.last(where: { $0.type == "WritingMode" }) else { return false }
        return ValueExtractors.normalize(ValueExtractors.extractKeyword(mode.data)) != "HORIZONTAL_TB"
    }

    /// A word on a plain ground, alone in its block, is drawn right as a box already.
    private static func isLoneGround(_ children: [IRComponent]) -> Bool {
        // Wave 60: the measured style of a loaded page writes `transparent`, which is no ground.
        guard children.count == 1, children[0].properties.contains(where: { $0.type == "BackgroundColor" && !InertInitialValue.holds($0) })
        else { return false }
        return !children[0].properties.contains { p in
            (p.type.hasPrefix("Padding") || p.type.hasSuffix("Radius")) && ValueExtractors.extractPx(p.data) != 0
        }
    }

    private static func withLines(_ box: IRComponent, merged: [IRProperty], inherited: [IRProperty]) -> IRComponent {
        // An element without a box is not there (css-display-3 §2.5): a hidden label must not break the line.
        let children = (box.children ?? []).filter { !isHidden($0) }
        if children.allSatisfy(isMember) {
            guard children.contains(where: { !isBreak($0) }), !isLoneGround(children) else { return box }
            let runs = Self.runs(children)
            return folds(children, runs, merged, box.meta?.lang)
                ? box.withContent(text: box.text, children: children, runs: runs) : box
        }
        // Among blocks only: beside an inline-block or an image the group shares ITS line.
        guard children.allSatisfy({ isMember($0) || TextAmongBlocks.isInFlowBlock($0) || ComponentRenderer.isOutOfFlow($0) })
        else { return box }
        var out: [IRComponent] = []
        var group: [IRComponent] = []
        func close() {
            defer { group = [] }
            guard group.contains(where: { !isBreak($0) }), !isLoneGround(group) else { out += group; return }
            let runs = Self.runs(group)
            guard folds(group, runs, inherited, box.meta?.lang) else { out += group; return }
            out.append(line(group[0], children: group, text: nil, runs: runs, lang: box.meta?.lang))
        }
        for child in children {
            if isMember(child) { group.append(child) } else { close(); out.append(child) }
        }
        close()
        return box.withChildren(out)
    }

    /// The anonymous block around a line; named after its first box, or the box it is cut from.
    static func line(_ named: IRComponent, children: [IRComponent]?, text: String?, runs: [IRRun]?, lang: String?) -> IRComponent {
        IRComponent(id: named.id + "#line", name: named.name + "#line",
                    properties: [IRProperty(type: "Display", data: .string("BLOCK"))],
                    selectors: nil, media: nil, children: children, slot: nil, text: text, pseudos: nil,
                    meta: IRMeta(lang: lang, runs: runs)).made
    }

    /// The children in order, a space where the source has one between two of them.
    static func runs(_ children: [IRComponent]) -> [IRRun] {
        let spaces = InlineAtomSpacing.after(children, outOfFlow: { _ in false })
        return children.enumerated().flatMap { i, child -> [IRRun] in
            let member = IRRun(child: child.name.isEmpty ? child.id : child.name)
            return spaces[i] && i + 1 < children.count ? [member, IRRun(text: " ")] : [member]
        }
    }

    private static func isHidden(_ c: IRComponent) -> Bool {
        MarginCollapse.rawDisplayKeyword(c) == "NONE" && c.selectors?.isEmpty != false && c.media?.isEmpty != false
    }

    static func isBreak(_ c: IRComponent) -> Bool { c.meta?.sourceTag?.lowercased() == "br" }

    /// Text in a phrase tag, or a `<br>`, in the flow and without generated content.
    static func isMember(_ child: IRComponent) -> Bool { isExact(child) || LineFold.takes(child) }

    /// A member the exact fold may take.
    private static func isExact(_ child: IRComponent) -> Bool {
        // A `<br>` with a line height of its own makes a line the fold does not model.
        if isBreak(child) { return !child.properties.contains { $0.type == "LineHeight" } }
        // A badge of one word stands in the line like a span.
        let c = WordBox.asSpan(child) ?? child
        guard let tag = c.meta?.sourceTag?.lowercased(), InlineSpanRing.styledMemberTags.contains(tag),
              // Weights set on a part of the text (`textStyles`) do not travel through the fold.
              c.pseudos == nil, c.meta?.textStyles?.isEmpty != false, c.text?.isEmpty == false || c.meta?.runs?.isEmpty == false,
              // A `mark` without a colour keeps the browser's; in a line it would take the paragraph's.
              c.properties.contains(where: { $0.type == "Color" })
                || !InheritedInk.withheld(inheritedOnly: true, wptCapture: true, sourceTag: tag),
              !ComponentRenderer.isOutOfFlow(c), !MarginCollapse.childIsFloated(c) else { return false }
        return MarginCollapse.rawDisplayKeyword(c).map { $0 == "INLINE" } ?? true
    }

    private static func line(_ properties: [IRProperty], _ children: [IRComponent], _ runs: [IRRun]) -> IRComponent {
        IRComponent(id: "", name: "", properties: properties, selectors: nil, media: nil, children: children, slot: nil,
                    text: nil, pseudos: nil, meta: IRMeta(runs: runs))
    }

    static func folds(_ children: [IRComponent], _ runs: [IRRun], _ properties: [IRProperty], _ lang: String?) -> Bool {
        if InlineRunFlow.fold(runs: runs, children: children, totalChildCount: children.count,
                              containerProperties: properties, containerLang: lang) != nil { return true }
        // Wave 60: a line with a box on it, or a member that loses a declaration.
        return LineFold.fold(line([], children, runs), children: children, properties: properties, font: .asked) != nil
    }
}
