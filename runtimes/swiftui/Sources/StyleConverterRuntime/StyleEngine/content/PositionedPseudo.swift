//
//  PositionedPseudo.swift
//  StyleEngine/content — the positioned half of the generated-box bridge
//  (PseudoBoxBridge.claim): a `::before` / `::after` with
//  `position: absolute | fixed`.
//
//  Twin: runtimes/compose/.../content/PositionedPseudo.kt.
//

import Foundation

/// Raw declarations of an out-of-flow generated box, typed for the wire.
enum PositionedPseudo {

    /// A raw declaration, trimmed and lower-cased.
    private static func raw(_ decls: [String: IRValue], _ name: String) -> String? {
        decls[name]?.stringValue?.trimmingCharacters(in: .whitespaces).lowercased()
    }

    /// "ABSOLUTE" / "FIXED" for a box out of flow, nil for any other position.
    static func keyword(_ decls: [String: IRValue]) -> String? {
        guard let p = raw(decls, "position"), p == "absolute" || p == "fixed" else { return nil }
        return p.uppercased()
    }

    /// The display of an out-of-flow box that does not declare a block-level
    /// one: CSS 2.1 §9.7 makes it `block`. nil leaves the ordinary rule in
    /// charge: no position, a block-level value of its own, or `none` /
    /// `contents` (no box at all, before-dynamic-display-none).
    static func display(_ decls: [String: IRValue], position: String?) -> String? {
        guard position != nil else { return nil }
        switch raw(decls, "display") {
        // Undeclared, or inline-level: blockified.
        case nil, "inline", "inline-block", "block": return "BLOCK"
        default: return nil
        }
    }

    /// Is there a box at all? `content: normal | none` (or none declared)
    /// generates nothing (css-content-3 §2).
    static func generates(_ decls: [String: IRValue]) -> Bool {
        guard let content = raw(decls, "content") else { return false }
        return content != "none" && content != "normal"
    }

    /// `root` with every positioned generated box as a real child, in CSS 2.1
    /// §12.1 order. Done on the whole tree, before the renderer, because a box
    /// whose containing block is the page is lifted by a walk over the tree
    /// (FixedHoist.split) that a box made during rendering would miss.
    ///
    /// - Parameter plainLine: no ancestor sets up its lines (PseudoInlineBox needs it).
    static func mounted(_ root: IRComponent, plainLine: Bool = true) -> IRComponent {
        // Most trees carry no bucket: hand the same value back.
        guard carriesPseudos(root) else { return root }
        let plain = plainLine && PseudoInlineBox.keepsPlainLine(root)
        let kids = root.children.map { list in list.map { mounted($0, plainLine: plain) } }
        let host = copy(root, children: kids, pseudos: root.pseudos)
        guard let bucket = host.pseudos?.objectValue else { return host }
        let pseudos = PseudoPercentages.resolved(host, bucket)
        let roles = ["before", "after"].filter { role in
            let claim = PseudoBoxBridge.claim(bucket: pseudos[role], role: role, hostRole: host.meta?.role)
            return claim?.properties.contains { $0.type == "Position" } ?? false
        }
        guard !roles.isEmpty else { return plain ? PseudoInlineBox.resolve(host) : host }
        // Wave 60: beside a sentence of runs, which goes into the anonymous block it is anyway (CSS 2.1 §9.2.1.1).
        if host.meta?.runs?.isEmpty == false, let cut = besideLine(host, pseudos, roles) { return cut }
        let only = pseudos.filter { roles.contains($0.key) }
        let folded = PseudoTextFold.resolve(copy(host, children: host.children, pseudos: .object(only)))
        // The fold refuses a host with meta.runs (and says so): leave it whole.
        guard folded.children?.count != host.children?.count else { return host }
        // The bucket is used up, or the renderer's own fold would draw it again.
        let rest = pseudos.filter { !roles.contains($0.key) }
        return copy(folded, children: folded.children, pseudos: rest.isEmpty ? nil : .object(rest))
    }

    /// Wave 60: are the generated boxes of `host` all positioned ones? Its line is then its own text.
    static func holdsOnlyPlaced(_ host: IRComponent) -> Bool {
        guard let pseudos = host.pseudos?.objectValue, !pseudos.isEmpty else { return false }
        return pseudos.allSatisfy { role, bucket in
            guard ["before", "after"].contains(role), let decls = bucket["properties"]?.objectValue else { return false }
            return !generates(decls) || PseudoBoxBridge.claim(bucket: bucket, role: role, hostRole: host.meta?.role)?
                .properties.contains { $0.type == "Position" } == true
        }
    }

    /// `host` with its positioned boxes around one line box that holds its runs; nil when the line does not fold.
    private static func besideLine(_ host: IRComponent, _ pseudos: [String: IRValue], _ roles: [String]) -> IRComponent? {
        guard let runs = host.meta?.runs, let members = host.children, host.meta?.textStyles?.isEmpty != false,
              ["", "BLOCK", "LIST_ITEM", "FLOW_ROOT"].contains(MarginCollapse.rawDisplayKeyword(host) ?? ""),
              AnonymousLine.folds(members, runs, host.properties, host.meta?.lang) else { return nil }
        let line = AnonymousLine.line(host, children: members, text: nil, runs: runs, lang: host.meta?.lang)
        func boxes(_ role: String) -> [IRComponent] {
            guard roles.contains(role),
                  let claim = PseudoBoxBridge.claim(bucket: pseudos[role], role: role, hostRole: host.meta?.role) else { return [] }
            return [PseudoTextFold.boxComponent(host, role, claim)]
        }
        let rest = pseudos.filter { !roles.contains($0.key) }
        let bare = host.withContent(text: nil, children: boxes("before") + [line] + boxes("after"), runs: nil)
        return copy(bare, children: bare.children, pseudos: rest.isEmpty ? nil : .object(rest))
    }

    /// Does this box or anything below it carry a pseudo bucket?
    static func carriesPseudos(_ c: IRComponent) -> Bool {
        c.pseudos != nil || (c.children ?? []).contains(where: carriesPseudos)
    }

    /// `c` with other children and buckets, every other field verbatim.
    private static func copy(_ c: IRComponent, children: [IRComponent]?, pseudos: IRValue?) -> IRComponent {
        IRComponent(id: c.id, name: c.name, properties: c.properties,
                    selectors: c.selectors, media: c.media,
                    children: children, slot: c.slot,
                    text: c.text, pseudos: pseudos, meta: c.meta,
                    variables: c.variables)
    }

    /// Does the box declare `inset` and a side of its own as well? The later of the two holds, and the
    /// wire does not say which that is: its keys stand in the order of their FIRST appearance.
    static func insetMeetsSide(_ decls: [String: IRValue]) -> Bool {
        let names = Set(decls.keys.map { $0.trimmingCharacters(in: .whitespaces).lowercased() })
        let sides: Set<String> = ["top", "right", "bottom", "left"]
        return names.contains("inset") && !names.isDisjoint(with: sides)
    }

    /// `inset: 0 10px` as the four sides, in the shorthand's own order (CSS 2.1 §8.3 fill-in
    /// rule); nil when one of them is not in px (css-anchor-position/anchor-fixed-pos-descendant).
    static func insets(_ value: String) -> [IRProperty]? {
        let parts = value.split(whereSeparator: { $0.isWhitespace }).map(String.init)
        guard (1...4).contains(parts.count) else { return nil }
        let top = parts[0]
        let right = parts.count > 1 ? parts[1] : top
        let bottom = parts.count > 2 ? parts[2] : top
        let left = parts.count > 3 ? parts[3] : right
        let typed = [inset("top", top), inset("right", right), inset("bottom", bottom), inset("left", left)]
        let sides = typed.compactMap { $0 }
        return sides.count == 4 ? sides : nil
    }

    /// `top: 10px` as the wire's `{"px": 10}`; nil for any other unit.
    static func inset(_ name: String, _ value: String) -> IRProperty? {
        let text = value.trimmingCharacters(in: .whitespaces).lowercased()
        let px: Double
        // A bare 0 is a legal length (css-values-4 §6).
        if text == "0" { px = 0 }
        else if text.hasSuffix("px"), let v = Double(text.dropLast(2)) { px = v }
        else { return nil }
        let type = name.trimmingCharacters(in: .whitespaces).lowercased().capitalized
        return IRProperty(type: type, data: .object(["px": .double(px)]))
    }
}
