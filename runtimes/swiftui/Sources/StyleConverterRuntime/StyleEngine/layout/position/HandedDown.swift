//
//  HandedDown.swift
//  StyleEngine/layout/position — wave 62: what the wrappers of a lifted box
//  (AncestorLift) still give it.
//
//  Inheritance goes by the tree, not by the containing block (css-cascade-4 §7.1): a
//  badge in an `h3` is bold, `font-size: .5em` counts from the wrapper, a custom
//  property and a `@media` rule of the wrapper hold for it, and `display: none` takes
//  it away. The renderer knows how to work all that out for a component, so the
//  wrappers go with the box as SHELLS: components that are resolved like any other,
//  publish what children inherit, and draw nothing (ComponentRenderer.shellBody).
//
//  Compose twin: HandedDown.kt.
//

import Foundation

/// `wrappers`: the shells, outermost first; `own`: the declarations of the box without theirs.
struct HandedDown: Equatable {
    let wrappers: [IRComponent]
    let own: [IRProperty]

    static func == (a: HandedDown, b: HandedDown) -> Bool {
        a.own == b.own && a.wrappers.map(\.id) == b.wrappers.map(\.id)
    }

    /// `box` inside its shells: the outermost one, with one child each.
    func around(_ box: IRComponent) -> IRComponent {
        let bare = box.withProperties(own).withMeta { $0.handedDown = nil }
        return wrappers.reversed().reduce(bare) { inner, shell in shell.withChildren([inner]) }
    }

    private static let mark = "#shell"

    static func isShell(_ c: IRComponent) -> Bool { c.id.hasSuffix(mark) }

    /// `wrapper` as a shell, or nil when it has nothing to hand down.
    static func shell(_ wrapper: IRComponent) -> IRComponent? {
        let tag = wrapper.meta?.sourceTag.flatMap { styledTags.contains($0.lowercased()) ? $0 : nil }
        let base = handed(wrapper.properties)
        let media = (wrapper.media ?? []).map { IRMedia(query: $0.query, properties: handed($0.properties, conditional: true)) }
            .filter { !$0.properties.isEmpty }
        let states = (wrapper.selectors ?? []).map { IRSelector(condition: $0.condition, properties: handed($0.properties, conditional: true)) }
            .filter { !$0.properties.isEmpty }
        if tag == nil, base.isEmpty, media.isEmpty, states.isEmpty, wrapper.variables?.isEmpty != false { return nil }
        let written = wrapper.meta?.written
        let meta = tag == nil && written == nil ? nil : IRMeta(sourceTag: tag).with { $0.written = written }
        return IRComponent(id: wrapper.id + mark, name: wrapper.name + mark, properties: base,
                           selectors: states.isEmpty ? nil : states, media: media.isEmpty ? nil : media,
                           children: nil, slot: nil, text: nil, pseudos: nil, meta: meta, variables: wrapper.variables).made
    }

    /// The user-agent sheet gives these a font or a list style (HTML §15.3); any other tag would only start rules of its own box.
    private static let styledTags: Set<String> = [
        "h1", "h2", "h3", "h4", "h5", "h6", "b", "strong", "em", "i", "cite", "var", "dfn", "address",
        "code", "pre", "kbd", "samp", "tt", "small", "big", "sub", "sup", "ul", "ol", "menu", "dir",
    ]

    /// What reaches a child. A rule of a bucket may also take the wrapper's box away, or give it back.
    private static func handed(_ properties: [IRProperty], conditional: Bool = false) -> [IRProperty] {
        properties.compactMap { p in
            if InheritedText.inheritedTypes.contains(p.type) || p.type == "All" { return p }
            guard conditional, p.type == "Display" else { return nil }
            return isNone(p) ? p : IRProperty(type: "Display", data: .string("BLOCK"))
        }
    }

    private static func isNone(_ p: IRProperty) -> Bool { ValueExtractors.extractKeyword(p.data)?.uppercased() == "NONE" }

    /// Is there no box in force? Asked by the renderer when the shell is resolved.
    static func isGone(_ resolved: [IRProperty]) -> Bool { resolved.last { $0.type == "Display" }.map(isNone) == true }
}
