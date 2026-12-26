//
//  ContentsPseudoText.swift
//  StyleConverterRuntime — wave 58, lane L2 (U5).
//
//  Generated text beside other content. CSS 2.1 §12.1 puts a ::before /
//  ::after INSIDE its element; the text fold of the renderer does that for an
//  element that holds only text. Left were, in css-display/
//  display-contents-fieldset-002:
//   - a `display: contents` element: it has no box, but its generated text
//     stays (css-display-3 §2.5). ContentsUnboxing kept the box to have
//     something that could carry the text, and drew its border;
//   - an ::after behind block children, which was not drawn at all.
//  Here the text becomes the element's own text, or an anonymous text child,
//  and the bucket is dropped. Done on the whole tree, like PositionedPseudo.
//  Twin: runtimes/compose/.../content/ContentsPseudoText.kt.
//

import Foundation

enum ContentsPseudoText {

    private static let blockLevel: Set<String> =
        ["BLOCK", "FLOW_ROOT", "FLEX", "GRID", "TABLE", "LIST_ITEM"]

    /// `root` with the generated text of these shapes in its place.
    static func mounted(_ root: IRComponent) -> IRComponent {
        // Most trees carry no bucket: hand the same value back.
        guard PositionedPseudo.carriesPseudos(root) else { return root }
        let children = root.children.map { $0.map(mounted) }
        let host = copy(root, text: root.text, children: children, pseudos: root.pseudos, meta: root.meta)
        guard let pseudos = host.pseudos?.objectValue, !pseudos.isEmpty else { return host }
        // `meta.runs` names the content already; the root has its own path.
        guard host.meta?.runs == nil, host.meta?.role != "body-root" else { return host }
        guard pseudos.keys.allSatisfy({ $0 == "before" || $0 == "after" }) else { return host }
        guard host.selectors?.isEmpty ?? true, host.media?.isEmpty ?? true else { return host }
        // Every bucket must be plain text, or the order of the parts would change.
        var text: [String: String] = [:]
        for (role, bucket) in pseudos {
            guard let plain = plainText(bucket, role: role, host: host) else { return host }
            text[role] = plain
        }
        let boxless = ContentsUnboxing.isDisplayContents(host.properties)
        guard boxless ? unpositioned(host) : fitsInBox(host, text) else { return host }
        let own = (text["before"] ?? "") + (host.text ?? "")
        let after = text["after"] ?? ""
        // Ranges of the element's own text stand behind the ::before now.
        let meta = TextRanges.moved(host.meta, behind: text["before"])
        guard let kids = host.children, !kids.isEmpty else {
            return copy(host, text: own + after, children: host.children, pseudos: nil, meta: meta)
        }
        let placed = after.isEmpty ? kids : trailing(kids, after, host)
        return copy(host, text: own.isEmpty ? nil : own, children: placed, pseudos: nil, meta: meta)
    }

    /// The text of a bucket without a box or a style of its own, else nil.
    private static func plainText(_ bucket: IRValue, role: String, host: IRComponent) -> String? {
        guard PseudoBoxBridge.claim(bucket: bucket, role: role, hostRole: host.meta?.role) == nil else { return nil }
        // The em base is moot: a bucket with a font size is refused here.
        guard let run = PseudoTextBridge.inlineRun(bucket: bucket, role: role, emBasePx: 16) else { return nil }
        return run.styling.isEmpty ? run.text : nil
    }

    /// A positioned contents element keeps its box (ContentsUnboxing.isUnboxable).
    private static func unpositioned(_ host: IRComponent) -> Bool {
        let position = FieldsetValues.keyword(host.properties, "Position")
        return position == nil || position == "STATIC"
    }

    /// An ::after behind block children; every other host with a box stays
    /// with the renderer's text fold (which also covers Compose's frame case).
    private static func fitsInBox(_ host: IRComponent, _ text: [String: String]) -> Bool {
        guard let children = host.children, !children.isEmpty else { return false }
        // Text on one line with an inline child needs line layout, not a child.
        return text["after"] != nil && text["before"] == nil && children.allSatisfy(isBlockOrText)
    }

    private static func isBlockOrText(_ c: IRComponent) -> Bool {
        if isBoxlessText(c) { return true }
        guard let display = FieldsetValues.keyword(c.properties, "Display") else { return false }
        return blockLevel.contains(display)
    }

    /// A contents element that is nothing but text (its bucket is folded by now).
    private static func isBoxlessText(_ c: IRComponent) -> Bool {
        ContentsUnboxing.isUnboxable(c) && (c.children?.isEmpty ?? true) && !(c.text ?? "").isEmpty
    }

    /// `children` with `after` behind the last one: on its line, or as a line of its own.
    private static func trailing(_ children: [IRComponent], _ after: String, _ host: IRComponent) -> [IRComponent] {
        // One uniform run, so nothing the text would inherit may differ.
        if let last = children.last, isBoxlessText(last), InheritedText.inheritable(from: last.properties).isEmpty {
            let longer = copy(last, text: (last.text ?? "") + after, children: last.children, pseudos: nil, meta: last.meta)
            return Array(children.dropLast()) + [longer]
        }
        let line = IRComponent(id: "\(host.id)::after", name: "\(host.name)::after",
                               properties: [], selectors: nil, media: nil, children: nil,
                               slot: nil, text: after, pseudos: nil, meta: nil)
        return children + [line]
    }

    /// `c` with other text, children, buckets and meta, every other field verbatim.
    private static func copy(_ c: IRComponent, text: String?, children: [IRComponent]?, pseudos: IRValue?,
                             meta: IRMeta?) -> IRComponent {
        IRComponent(id: c.id, name: c.name, properties: c.properties,
                    selectors: c.selectors, media: c.media,
                    children: children, slot: c.slot,
                    text: text, pseudos: pseudos, meta: meta,
                    variables: c.variables)
    }
}
