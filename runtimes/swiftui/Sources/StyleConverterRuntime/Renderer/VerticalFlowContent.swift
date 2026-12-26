//
//  VerticalFlowContent.swift
//  Renderer — wave 59 (lane L5, U1): what stands in a box that declares
//  `writing-mode: vertical-rl | vertical-lr`, written so that the vertical
//  seams can lay it out.
//
//  1. Generated text belongs to the line. An `inside` marker and a `::before`
//     are the first inline content of their element (css-lists-3 §3.1, CSS 2.1
//     §12.1). Only the `::before` of a tag with UA block margins (`p`, `h1`): any
//     other may be inline, and keeps its path. The horizontal paths draw them in a row BESIDE the element's
//     text, which in a vertical box is a column of its own. Here they become
//     the start of the text, and `VerticalBoxLine` puts them on its line.
//  2. The UA block margins of `p`, `ul` and their like (HTML §15.3) stand on the
//     BLOCK axis, left and right here (css-logical-1 §4.1). Siblings collapse
//     (CSS 2.1 §8.3.1: the larger one); at the ends of the box they stay, since
//     a box with its own writing mode is a block formatting context
//     (css-writing-modes-4 §7.3). Without them the paragraphs of css-counter-
//     styles/counter-style-at-rule/disclosure-styles stood shoulder to shoulder.
//
//  A rewrite of the document, once, where the writing mode is declared; the
//  seams themselves stay as they are. Compose twin:
//  core/renderer/VerticalFlowContent.kt.
//

import Foundation

enum VerticalFlowContent {

    /// Margins on the block axis of a vertical box; one of them is an author's word.
    private static let blockMargins: Set<String> = ["MarginLeft", "MarginRight", "MarginBlockStart", "MarginBlockEnd"]
    /// `display` values of a box that is not on its parent's line.
    private static let blockLevel: Set<String> = ["", "BLOCK", "FLOW_ROOT", "LIST_ITEM", "FLEX", "GRID", "TABLE"]
    private static let listTypes: Set<String> = ["ListStyleType", "ListStylePosition", "ListStyle"]

    /// `component` with its content rewritten, or nil when there is nothing to
    /// do (also for a component this made). `inherited`: what its parent hands down.
    static func resolve(_ component: IRComponent, inherited: [IRProperty]) -> IRComponent? {
        guard let old = component.children, !old.isEmpty else { return nil }
        let mode = keyword(component.properties, "WritingMode")
        guard mode == "VERTICAL_RL" || mode == "VERTICAL_LR" else { return nil }
        let own = inherited + component.properties
        let lists = own.filter { listTypes.contains($0.type) }
        let written = old.map { generated($0, lists: lists) }
        var children = zip(old, written).map { $1 ?? $0 }
        var changed = written.contains { $0 != nil }
        // Inside a parent of the same mode it is no formatting context of its own.
        let parent = keyword(inherited, "WritingMode")
        let alone = parent != "VERTICAL_RL" && parent != "VERTICAL_LR"
        if alone, (component.text ?? "").isEmpty,
           let spaced = margins(children, own: own, rightToLeft: mode == "VERTICAL_RL") {
            children = spaced
            changed = true
        }
        return changed ? component.withChildren(children) : nil
    }

    // MARK: - 1. Generated text

    /// `box` and what is in it with markers and `::before` text in the text, or nil.
    private static func generated(_ box: IRComponent, lists: [IRProperty]) -> IRComponent? {
        // Its own writing mode: it is rewritten by itself, or it is horizontal.
        if box.properties.contains(where: { $0.type == "WritingMode" }) { return nil }
        let own = lists + box.properties.filter { listTypes.contains($0.type) }
        guard let children = box.children, !children.isEmpty else {
            return box.meta?.sourceTag?.lowercased() == "li" ? marked(box, lists: own) : withBefore(box)
        }
        let new = children.map { generated($0, lists: own) }
        guard new.contains(where: { $0 != nil }) else { return nil }
        return box.withChildren(zip(children, new).map { $1 ?? $0 })
    }

    /// An `<li>` of plain text with a string marker inside it. Counter styles
    /// keep their path: their text needs the list's numbering.
    private static func marked(_ item: IRComponent, lists: [IRProperty]) -> IRComponent? {
        guard isPlainText(item), plainMarker(item, only: true),
              let style = ListMarkerResolver.resolve(parentTag: "ul", parentProperties: lists, childProperties: []),
              style.position == .inside, let marker = style.markerString, !marker.isEmpty else { return nil }
        // The marker is spent; what is left is a block of text.
        let meta = TextRanges.moved(item.meta, behind: marker)?.with { $0.sourceTag = nil }
        return rewritten(item, properties: blockified(item.properties), text: marker + (item.text ?? ""), meta: meta)
    }

    private static func withBefore(_ box: IRComponent) -> IRComponent? {
        // Only a box that is block-level by its tag; an inline one is on its parent's line.
        guard let before = box.pseudos?["before"], isPlainText(box), plainMarker(box, only: false),
              UABlockMarginFontBasis.uaBlockMarginEm(forTag: box.meta?.sourceTag) != nil,
              // A styled `::before` cannot be part of one uniform text.
              let run = PseudoTextBridge.inlineRun(bucket: before, role: "before", emBasePx: 16),
              run.styling.isEmpty else { return nil }
        return rewritten(box, properties: box.properties, text: run.text + (box.text ?? ""),
                         meta: TextRanges.moved(box.meta, behind: run.text))
    }

    private static func isPlainText(_ box: IRComponent) -> Bool {
        guard let text = box.text, !text.isEmpty else { return false }
        return box.meta?.runs == nil && (box.meta?.decorations ?? []).isEmpty
    }

    /// Is a `::marker` in the box's own font, so that one text can hold both?
    /// `only`: no other pseudo-element beside it; else a `::before` may be.
    private static func plainMarker(_ box: IRComponent, only: Bool) -> Bool {
        guard let bag = box.pseudos?.objectValue else { return true }
        let others = bag.keys.filter { $0 != "marker" && (only || $0 != "before") }
        guard others.isEmpty else { return false }
        let own = bag["marker"]?["properties"]?.objectValue ?? [:]
        return own.values.allSatisfy { $0.stringValue == "inherit" }
    }

    private static func rewritten(_ box: IRComponent, properties: [IRProperty], text: String,
                                  meta: IRMeta?) -> IRComponent {
        IRComponent(id: box.id, name: box.name, properties: properties, selectors: box.selectors,
                    media: box.media, children: nil, slot: box.slot, text: text, pseudos: nil, meta: meta,
                    variables: box.variables)
    }

    // MARK: - 2. Margins

    /// `children` with the UA margins as physical ones, already collapsed, or nil.
    private static func margins(_ children: [IRComponent], own: [IRProperty], rightToLeft: Bool) -> [IRComponent]? {
        let em = UABlockMarginFontBasis.ownFontSizePx(own, inheritedPx: 16, sourceTag: nil)
        var ids: [String] = []
        var gaps: [CGFloat] = []
        for child in children where isInFlow(child) {
            // An author's margin, a line, a baked box or an empty one: this
            // does not know the whole answer, so the container stays as it is.
            let empty = (child.children ?? []).isEmpty && (child.text ?? "").isEmpty
            let declared = child.properties.contains { blockMargins.contains($0.type) }
            if declared || empty || !isBlockLevel(child) || BakedLayoutSignature.bakedPhysicalBox(child.properties) {
                return nil
            }
            let tag = child.meta?.sourceTag
            let basis = UABlockMarginFontBasis.ownFontSizePx(child.properties, inheritedPx: em ?? 16, sourceTag: tag)
            ids.append(child.id)
            gaps.append(UABlockMargin.vertical(forTag: tag, ownFontSizePx: basis ?? em).top)
        }
        guard gaps.contains(where: { $0 != 0 }) else { return nil }
        return children.map { child in
            guard let n = ids.firstIndex(of: child.id) else { return child }
            // The gap between two siblings is written on the later one.
            let start = max(gaps[n], n > 0 ? gaps[n - 1] : 0)
            let end = n == gaps.count - 1 ? gaps[n] : 0
            var properties = blockified(child.properties)
            properties.append(px(rightToLeft ? "MarginRight" : "MarginLeft", start))
            properties.append(px(rightToLeft ? "MarginLeft" : "MarginRight", end))
            return child.withProperties(properties)
        }
    }

    private static func px(_ type: String, _ value: CGFloat) -> IRProperty {
        IRProperty(type: type, data: .object(["px": .double(Double(value))]))
    }

    /// Says `display: block`, which the tag alone said before.
    private static func blockified(_ properties: [IRProperty]) -> [IRProperty] {
        if properties.contains(where: { $0.type == "Display" }) { return properties }
        return properties + [IRProperty(type: "Display", data: .string("BLOCK"))]
    }

    private static func isInFlow(_ child: IRComponent) -> Bool {
        let position = keyword(child.properties, "Position")
        let float = keyword(child.properties, "Float")
        return position != "ABSOLUTE" && position != "FIXED" && (float.isEmpty || float == "NONE")
            && keyword(child.properties, "Display") != "NONE"
    }

    /// Block-level by its `display`, and not a bare text box (VerticalInlineLeaf).
    private static func isBlockLevel(_ child: IRComponent) -> Bool {
        guard blockLevel.contains(keyword(child.properties, "Display")) else { return false }
        return UABlockMarginFontBasis.uaBlockMarginEm(forTag: child.meta?.sourceTag) != nil
            || !VerticalInlineLeaf.isInline(child)
    }

    private static func keyword(_ properties: [IRProperty], _ type: String) -> String {
        ValueExtractors.normalize(ValueExtractors.extractKeyword(properties.last { $0.type == type }?.data))
    }
}
