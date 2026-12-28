//
//  PseudoChild.swift
//  StyleEngine/content — wave 60 (pseudo-with-unknown-declaration-is-lost,
//  block-before-is-drawn-after-the-text).
//
//  css-pseudo-4 §4.1: `::before` and `::after` make a box that stands as the first
//  and the last child of its element. Here they become exactly that, a child, with
//  typed declarations (PseudoDeclarations). Everything an element can do then works
//  for them: padding, a round badge, a flex item, a line of its own, an absolute bar.
//
//  Before, a generated text was either folded into the element's text, which can
//  carry a colour and a size, or one of a few boxes; one declaration more and the
//  whole pseudo-element was gone. Those older readers still answer first where they
//  understand every declaration, so nothing that was right changes.
//
//  Twin: content/PseudoChild.kt on Compose.
//

import Foundation

enum PseudoChild {

    private static let roles = ["before", "after"]

    /// `host` with its generated boxes as children, or `host` itself. `em` is its computed font size.
    static func mounted(_ whole: IRComponent, em: Double) -> IRComponent {
        guard let written = whole.pseudos?.objectValue else { return whole }
        let pseudos = written.mapValues(withoutLoneSpace)
        // The older readers get the cleaned boxes, too.
        let host = pseudos == written ? whole : IRComponent(
            id: whole.id, name: whole.name, properties: whole.properties, selectors: whole.selectors, media: whole.media,
            children: whole.children, slot: whole.slot, text: whole.text, pseudos: .object(pseudos), meta: whole.meta, variables: whole.variables)
        guard host.meta?.role != "body-root", !replaced(host),
              roles.contains(where: { pseudos[$0] != nil }), !isRead(host, pseudos) else { return host }
        let before = box(host, "before", pseudos["before"], em), after = box(host, "after", pseudos["after"], em)
        guard before != nil || after != nil else { return host }
        let rest = pseudos.filter { !roles.contains($0.key) }
        let out = isItemHost(host)
            ? items(host, before, after) : flow(host, before, after)
        return IRComponent(id: out.id, name: out.name, properties: out.properties, selectors: out.selectors, media: out.media,
                           children: out.children, slot: out.slot, text: out.text,
                           pseudos: rest.isEmpty ? nil : .object(rest), meta: out.meta, variables: out.variables)
    }

    /// `content: " "` on a block, the clearfix of a thousand sheets: a line of white space alone is no line
    /// (css-text-3 §4.1.1, CSS 2.1 §9.4.2), so the box is as empty as with `content: ""`.
    private static func withoutLoneSpace(_ bucket: IRValue) -> IRValue {
        guard var fields = bucket.objectValue, var decls = fields["properties"]?.objectValue else { return bucket }
        func word(_ name: String) -> String { decls[name]?.stringValue?.trimmingCharacters(in: .whitespaces).lowercased() ?? "" }
        let isBlock = blockDisplays.contains(word("display")) || !["", "none"].contains(word("float"))
            || ["absolute", "fixed"].contains(word("position"))
        let text = fields["_text"]?.stringValue ?? fields["text"]?.stringValue ?? RootPseudo.contentLiteral(decls["content"]?.stringValue ?? "", role: "before")
        guard isBlock, !word("white-space").hasPrefix("pre"), !text.isEmpty,
              text.allSatisfy({ " \t\n\r".contains($0) }) else { return bucket }
        decls["content"] = .string("\"\"")
        fields["properties"] = .object(decls)
        if fields["_text"] != nil { fields["_text"] = .string("") }
        if fields["text"] != nil { fields["text"] = .string("") }
        return .object(fields)
    }

    private static let blockDisplays: Set<String> = ["block", "table", "flow-root", "list-item", "flex", "grid"]

    /// Do the older readers draw both boxes, with everything they declare and in the right place?
    private static func isRead(_ host: IRComponent, _ pseudos: [String: IRValue]) -> Bool {
        let resolved = PseudoPercentages.resolved(host, pseudos)
        let hasText = !(host.text ?? "").isEmpty, hasChildren = host.children?.isEmpty == false
        // Without a box of its own there is no line here to stand on; the parent takes the text (css-display-3 §2.5).
        if ([host] + (host.children ?? [])).contains(where: { MarginCollapse.rawDisplayKeyword($0) == "CONTENTS" }) { return true }
        // A flex or grid container places every box as an item of its own.
        if isItemHost(host), hasText || hasChildren { return false }
        // Wave 60: an inline element is a member of its parent's line. There a text that waits in the bucket made
        // it a box of its own; as a child it is a piece of the line like every other.
        if hasText || hasChildren, host.meta?.sourceTag?.lowercased() != "button", BlockMarginRun.isInline(host, MarginCollapse.rawDisplayKeyword(host)), roles.contains(where: { role in
            guard let bucket = resolved[role], PseudoBoxBridge.claim(bucket: bucket, role: role, hostRole: host.meta?.role) == nil else { return false }
            return PseudoTextBridge.inlineRun(bucket: bucket, role: role, emBasePx: 16) != nil
        }) { return false }
        if !hasChildren, host.meta?.runs == nil, roles.filter({ pseudos[$0] != nil }).count == 1,
           PseudoInlineBox.resolve(host).children?.count == 2 { return true }
        return roles.allSatisfy { role in
            guard let bucket = resolved[role] else { return true }
            if let claim = PseudoBoxBridge.claim(bucket: bucket, role: role, hostRole: host.meta?.role) {
                // In the flow it is drawn behind the element's text.
                return claim.properties.contains { $0.type == "Position" } || !(role == "before" && hasText || host.meta?.runs != nil)
            }
            guard let run = PseudoTextBridge.inlineRun(bucket: bucket, role: role, emBasePx: 16) else { return false }
            if !run.styling.isEmpty { return !hasText && !hasChildren }
            // The text is folded into the element's own one; behind children it is not.
            return role == "before" ? !hasChildren || host.meta?.runs?.first?.text != nil : !hasChildren && host.meta?.runs == nil
        }
    }

    private static func isItemHost(_ host: IRComponent) -> Bool {
        ["FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID"].contains(MarginCollapse.rawDisplayKeyword(host) ?? "")
    }

    private static func replaced(_ host: IRComponent) -> Bool {
        ["img", "input", "select", "textarea", "video", "canvas", "svg", "br", "hr", "iframe"].contains(host.meta?.sourceTag?.lowercased() ?? "")
    }

    // MARK: - The box

    private static func box(_ host: IRComponent, _ role: String, _ bucket: IRValue?, _ hostEm: Double) -> IRComponent? {
        guard let bucket, let decls = bucket["properties"]?.objectValue, PositionedPseudo.generates(decls) else { return nil }
        let size = decls["font-size"]?.stringValue.flatMap { PseudoValues.px($0.lowercased(), hostEm)
            ?? PseudoValues.percent($0.lowercased()).map { $0 / 100 * hostEm } } ?? hostEm
        var typed = PseudoDeclarations.typed(decls.filter { $0.key != "font-size" }, role: role, em: size)
        if decls["font-size"] != nil { typed.append(IRProperty(type: "FontSize", data: .object(["px": .double(size)]))) }
        let content = decls["content"]?.stringValue ?? ""
        let picture = content.lowercased().hasPrefix("url(")
        // Without baked text the content is a plain string, or one this runtime cannot make.
        let text = picture ? "" : bucket["_text"]?.stringValue ?? bucket["text"]?.stringValue ?? RootPseudo.contentLiteral(content, role: role)
        let id = "\(host.id)::\(role)", name = "\(host.name)::\(role)"
        if picture {
            // css-content-3 §2: a picture as the content; it keeps its own size, whatever the box declares.
            let meta = IRMeta(sourceTag: "img", attrs: IRAttrs(src: PseudoValues.url(content)))
            let image = component(id + "::image", name + "::image", [], nil, meta)
            return component(id, name, typed, nil, IRMeta(sourceTag: "span")).withChildren([image])
        }
        // The text of a generated grid is an item of it as well: the number in the hole of a ring.
        return GridTextItem.applied(component(id, name, typed, text.isEmpty ? nil : text, IRMeta(sourceTag: "span", lang: host.meta?.lang)))
    }

    private static func component(_ id: String, _ name: String, _ properties: [IRProperty], _ text: String?, _ meta: IRMeta) -> IRComponent {
        IRComponent(id: id, name: name, properties: properties, selectors: nil, media: nil, children: nil, slot: nil,
                    text: text, pseudos: nil, meta: meta)
    }

    // MARK: - Its place

    /// In a flex or grid container the boxes are items, and so is a text between them (css-flexbox-1 §4).
    private static func items(_ host: IRComponent, _ before: IRComponent?, _ after: IRComponent?) -> IRComponent {
        var kids = host.children ?? []
        if let text = host.text, !text.allSatisfy(\.isWhitespace), kids.isEmpty {
            kids = [IRComponent(id: "\(host.id)::text", name: "\(host.name)::text", properties: [IRProperty(type: "Display", data: .string("BLOCK"))],
                                selectors: nil, media: nil, children: nil, slot: nil, text: text, pseudos: nil, meta: TextRanges.taken(from: host))]
            return host.withContent(text: nil, children: [before, kids[0], after].compactMap { $0 }, runs: nil)
        }
        return host.withContent(text: host.text, children: [before].compactMap { $0 } + kids + [after].compactMap { $0 }, runs: host.meta?.runs)
    }

    private static func isPlaced(_ box: IRComponent) -> Bool { ComponentRenderer.isOutOfFlow(box) }

    private static func isAway(_ box: IRComponent?) -> Bool { box.map { ComponentRenderer.isOutOfFlow($0) || MarginCollapse.childIsFloated($0) } ?? false }

    private static func isBlock(_ box: IRComponent?) -> Bool {
        guard let box, !isAway(box) else { return false }
        return !BlockMarginRun.isInline(box, MarginCollapse.rawDisplayKeyword(box))
    }

    private static func flow(_ host: IRComponent, _ before: IRComponent?, _ after: IRComponent?) -> IRComponent {
        let kids = host.children ?? []
        let hasLine = !(host.text ?? "").allSatisfy(\.isWhitespace) || host.meta?.runs?.isEmpty == false
        let inline = { (b: IRComponent?) in b != nil && !isAway(b) && !isBlock(b) }
        var runs = host.meta?.runs ?? []
        var children = kids
        var ends = (first: before, last: after)
        // 1. The ones on the line, if there is a line or only inline children.
        if inline(before) || inline(after) {
            if runs.isEmpty {
                runs = kids.isEmpty ? (hasLine ? [IRRun(text: host.text ?? "")] : []) : AnonymousLine.runs(kids)
            }
            if inline(before), let before {
                children.insert(before, at: 0)
                runs.insert(IRRun(child: before.name), at: 0)
                ends.first = nil
            }
            if inline(after), let after {
                children.append(after)
                runs.append(IRRun(child: after.name))
                ends.last = nil
            }
        }
        let styles = host.meta?.textStyles
        // 2. Nothing else: the line is the element's own.
        guard ends.first != nil || ends.last != nil else {
            return host.withContent(text: host.text, children: children, runs: runs.isEmpty ? nil : runs)
        }
        // An inline element beside placed boxes only stays a piece of its parent's line, as wide as its text.
        if BlockMarginRun.isInline(host, MarginCollapse.rawDisplayKeyword(host)), [ends.first, ends.last].allSatisfy({ $0.map(isPlaced) ?? true }) {
            return host.withContent(text: host.text, children: [ends.first].compactMap { $0 } + children + [ends.last].compactMap { $0 },
                                    runs: runs.isEmpty ? nil : runs)
        }
        // 3. A block, a float or a placed box beside it: the line gets an anonymous box (CSS 2.1 §9.2.1.1).
        if !hasLine && children.count == kids.count {
            return host.withChildren([ends.first].compactMap { $0 } + kids + [ends.last].compactMap { $0 })
        }
        var line = AnonymousLine.line(host, children: children.isEmpty ? nil : children, text: host.text, runs: runs.isEmpty ? nil : runs, lang: host.meta?.lang)
        if let styles, !styles.isEmpty, var meta = line.meta {
            meta.textStyles = styles
            line = IRComponent(id: line.id, name: line.name, properties: line.properties, selectors: nil, media: nil, children: line.children,
                               slot: nil, text: line.text, pseudos: nil, meta: meta)
        }
        return host.withContent(text: nil, children: [ends.first, line, ends.last].compactMap { $0 }, runs: nil)
    }
}
