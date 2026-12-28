//
//  PseudoSpan.swift
//  StyleEngine/content — wave 60 (breadcrumb separators lost).
//
//  `li + li::before { content: "/"; margin-right: 6px; color: gray }`: an inline
//  generated box with a margin or a colour of its own, before the item's text or
//  link. The text fold (PseudoTextFold) refuses it, because it can only put more
//  letters into the element's one style; nothing was drawn. The paragraph fold does
//  know members with their own style, so the box becomes what it is in a browser:
//  a `<span>` as the first or last child (CSS 2.1 §12.1), named by `meta.runs`.
//
//  Done on the composed tree, before AnonymousLine, which then sees a line.
//
//  Refused, the bucket stays as it was: a `display` or any declaration that is not
//  in the table; an element that is a flex or grid container (the box would be an
//  item) or whose children are not all phrase members; a line that does not fold.
//  A bucket without margin and colour is left to the text fold.
//
//  Twin: content/PseudoSpan.kt on Compose.
//

import Foundation

enum PseudoSpan {

    static func applied(_ root: IRComponent) -> IRComponent { walk(root, inherited: ComputedLengths.rootPx) }

    private static func walk(_ root: IRComponent, inherited: Double) -> IRComponent {
        let em = ComputedLengths.fontPx(of: root, inherited: inherited) ?? inherited
        let kids = root.children.map { $0.map { walk($0, inherited: em) } }
        // Wave 60 (round 3): what neither a span nor the older readers can say is a child (PseudoChild).
        return PseudoChild.mounted(mounted(kids == nil ? root : root.withChildren(kids ?? [])), em: em)
    }

    private static func mounted(_ host: IRComponent) -> IRComponent {
        guard let pseudos = host.pseudos?.objectValue, host.meta?.role != "body-root",
              ["", "BLOCK", "INLINE", "LIST_ITEM", "TABLE_CELL"].contains(MarginCollapse.rawDisplayKeyword(host) ?? ""),
              (host.children ?? []).allSatisfy(AnonymousLine.isMember), host.meta?.textStyles?.isEmpty != false
        else { return host }
        let em = host.properties.last { $0.type == "FontSize" }.flatMap { ValueExtractors.extractPx($0.data) }.map(Double.init)
        let before = span(host, "before", pseudos["before"], em), after = span(host, "after", pseudos["after"], em)
        // Both or neither: a bucket that stays is folded into `text`, which is gone then.
        guard before != nil || after != nil, (before != nil) == (pseudos["before"] != nil),
              (after != nil) == (pseudos["after"] != nil) else { return host }
        guard var runs = runs(host) else { return host }
        var children = host.children ?? []
        if let before { children.insert(before, at: 0); runs.insert(IRRun(child: before.name), at: 0) }
        if let after { children.append(after); runs.append(IRRun(child: after.name)) }
        guard AnonymousLine.folds(children, runs, host.properties, host.meta?.lang) else { return host }
        let out = host.withContent(text: host.text, children: children, runs: runs)
        let rest = pseudos.filter { $0.key != "before" && $0.key != "after" }
        return IRComponent(id: out.id, name: out.name, properties: out.properties, selectors: out.selectors, media: out.media,
                           children: out.children, slot: out.slot, text: out.text,
                           pseudos: rest.isEmpty ? nil : .object(rest), meta: out.meta, variables: out.variables)
    }

    /// The element's own line: its runs, its text, or its children one after the other.
    private static func runs(_ host: IRComponent) -> [IRRun]? {
        if let runs = host.meta?.runs, !runs.isEmpty { return runs }
        let children = host.children ?? []
        if children.isEmpty { return (host.text ?? "").isEmpty ? [] : [IRRun(text: host.text ?? "")] }
        return (host.text ?? "").allSatisfy(\.isWhitespace) ? AnonymousLine.runs(children) : nil
    }

    private static func span(_ host: IRComponent, _ role: String, _ bucket: IRValue?, _ em: Double?) -> IRComponent? {
        guard let bucket, let text = bucket["_text"]?.stringValue, !text.isEmpty,
              let decls = bucket["properties"]?.objectValue else { return nil }
        var properties: [IRProperty] = []
        for (name, value) in decls.sorted(by: { $0.key < $1.key }) where name != "content" && name != "box-sizing" {
            guard let raw = value.stringValue, let typed = typed(name, raw, em) else { return nil }
            properties.append(typed)
        }
        guard !properties.isEmpty else { return nil }
        return IRComponent(id: "\(host.id)::\(role)", name: "\(host.name)::\(role)", properties: properties, selectors: nil,
                           media: nil, children: nil, slot: nil, text: text, pseudos: nil,
                           meta: IRMeta(sourceTag: "span", lang: host.meta?.lang))
    }

    /// The declarations a member of a line can have here.
    private static func typed(_ name: String, _ raw: String, _ em: Double?) -> IRProperty? {
        switch name {
        case "margin-left", "margin-right":
            guard let px = pixels(raw, em) else { return nil }
            return IRProperty(type: name == "margin-left" ? "MarginLeft" : "MarginRight", data: .object(["px": .double(px)]))
        case "color":
            guard case .typed(let color)? = PseudoRunStyle.convert(prop: name, raw: raw, emBasePx: em ?? 16) else { return nil }
            return color
        default:
            return nil
        }
    }

    /// px and rem; em only when the element says its size (css-values-4 §6.1.1).
    private static func pixels(_ raw: String, _ em: Double?) -> Double? {
        let value = raw.trimmingCharacters(in: .whitespaces).lowercased()
        if value == "0" { return 0 }
        if value.hasSuffix("px") { return Double(value.dropLast(2)) }
        if value.hasSuffix("rem") { return Double(value.dropLast(3)).map { $0 * 16 } }
        if value.hasSuffix("em"), let em { return Double(value.dropLast(2)).map { $0 * em } }
        return nil
    }
}
