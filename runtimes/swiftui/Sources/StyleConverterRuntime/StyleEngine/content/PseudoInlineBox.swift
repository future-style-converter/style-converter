//
//  PseudoInlineBox.swift
//  StyleEngine/content — wave 58 (L9 U3): a `::before` / `::after` with
//  `display: inline-block` and a px size, on one line with the element's text.
//
//  The text bridges refuse such a bucket (a text run has no size or
//  background), so css-cascade/scope-pseudo-element lost its red A and B boxes.
//
//  THE SHAPE, and why it is exact: beside a text of ONE word both members of the
//  line are atomic, and they stand side by side on the baseline (CSS 2.1 §9.4.2,
//  §10.8.1). The box's own content is one word in the same font, at its top, so
//  equal baselines are equal tops: the element becomes a flex row with
//  `align-items: flex-start`. (`baseline` is centred on Android and wrapped flex
//  items fill the line there, so neither is used.) A longer text can break inside
//  itself, which a flex item cannot follow, and the baseline of an empty box is
//  its bottom edge (§10.8.1): those stay with the text bridge, which refuses the
//  bucket and names it.
//  TODO: a line too narrow for the box and the word overflows here; CSS puts the
//  second one on a new line. Done on the tree, because `text-align` and
//  `direction` come from above. Twin: PseudoInlineBox.kt; the extractor keeps
//  the word space for the same shape (tools/titan/generated-space.mjs).
//

import Foundation

enum PseudoInlineBox {

    /// Inherited properties that place or shape a line in a way a flex row does not know.
    private static let lineSetters: Set<String> =
        ["TextAlign", "TextAlignLast", "TextIndent", "Direction", "WritingMode", "WhiteSpace", "LineHeight"]

    /// The displays of an element whose content is lines of text.
    private static let lineHosts: Set<String> = ["BLOCK", "INLINE_BLOCK", "FLOW_ROOT"]

    /// All a claimed box may declare; the px sizes and the colour are checked by the claim.
    private static let boxDeclarations: Set<String> =
        ["content", "display", "width", "height", "background", "background-color"]

    /// Does `component` leave the lines below it as they are by default?
    static func keepsPlainLine(_ component: IRComponent) -> Bool {
        !component.properties.contains { lineSetters.contains($0.type) }
    }

    /// `host` as a row of its box and its word, or the same value.
    static func resolve(_ host: IRComponent) -> IRComponent {
        guard let pseudos = host.pseudos?.objectValue, let text = host.text, isOneWord(text) else { return host }
        guard host.meta?.runs == nil, host.children?.isEmpty ?? true else { return host }
        let display = host.properties.last { $0.type == "Display" }?.data.stringValue?.uppercased()
        if let display, !lineHosts.contains(display) { return host }
        // One box: with two, the other bucket would need the same treatment or be lost.
        let roles = ["before", "after"].filter { pseudos[$0] != nil }
        guard roles.count == 1, let role = roles.first,
              let claim = claim(pseudos[role], role, host.meta?.role) else { return host }
        let box = PseudoTextFold.boxComponent(host, role, claim)
        // No-break spaces: a runtime may trim the ordinary ones off an item's edge.
        let kept = text.replacingOccurrences(of: " ", with: "\u{00A0}")
        let word = IRComponent(id: "\(host.id)::text", name: "\(host.name)::text", properties: [],
                               selectors: nil, media: nil, children: nil, slot: nil,
                               text: kept, pseudos: nil, meta: TextRanges.taken(from: host))
        var properties = host.properties.filter { $0.type != "Display" }
        let row = display == "INLINE_BLOCK" ? "INLINE_FLEX" : "FLEX"
        properties.append(IRProperty(type: "Display", data: .string(row)))
        properties.append(IRProperty(type: "AlignItems", data: .string("FLEX_START")))
        let rest = pseudos.filter { $0.key != role }
        return IRComponent(id: host.id, name: host.name, properties: properties,
                           selectors: host.selectors, media: host.media,
                           children: role == "before" ? [box, word] : [word, box],
                           slot: host.slot, text: nil,
                           pseudos: rest.isEmpty ? nil : .object(rest),
                           meta: host.meta, variables: host.variables)
    }

    /// One word, with the spaces the extractor kept beside the box.
    private static func isOneWord(_ text: String) -> Bool {
        text.range(of: "^\\s?\\S+\\s?$", options: .regularExpression) != nil
    }

    /// The box of a sized inline-block bucket, typed by the block bridge: as a
    /// flex item it is blockified anyway (css-flexbox-1 §4).
    private static func claim(_ bucket: IRValue?, _ role: String, _ hostRole: String?) -> PseudoBoxBridge.BoxClaim? {
        guard var fields = bucket?.objectValue, var decls = fields["properties"]?.objectValue,
              let display = decls["display"]?.stringValue,
              display.trimmingCharacters(in: .whitespaces).lowercased() == "inline-block",
              decls["width"] != nil, decls["height"] != nil,
              boxDeclarations.isSuperset(of: decls.keys) else { return nil }
        // One word of its own, see THE SHAPE.
        guard let own = fields["_text"]?.stringValue, !own.isEmpty,
              !own.contains(where: \.isWhitespace) else { return nil }
        decls["display"] = .string("block")
        fields["properties"] = .object(decls)
        return PseudoBoxBridge.claim(bucket: .object(fields), role: role, hostRole: hostRole)
    }
}
