//
//  PaintedInlineHost.swift
//  StyleEngine/typography/inline — wave 58 (lane L15, U7). A painted inline element
//  around a painted inline element, WPT css-cascade/scope-visited:
//  `<a style="background: coral">Visited <span style="background: white">Span</span></a>`.
//  TWIN of Compose's PaintedInlineHost.kt.
//
//  CSS 2.1 §10.6.3: the background of an inline box covers the font's content area
//  (19 px for 16 px Inter), not the 20 px line. The runtime draws the outer element as a
//  box, so it was 1 px higher and a fraction wider than the inner one, and a coral
//  hairline ran along the top and right of the white part. Inside a paragraph
//  (`<main>Main <a>…`) both are ranges of one text and agree; `asMember` gives a lone
//  element the same paragraph, the anonymous block box of CSS 2.1 §9.2.1.1.
//

import Foundation

enum PaintedInlineHost {

    /// What a text range can carry. Anything else (padding, a size, a position) needs the box.
    private static let textOnly: Set<String> = [
        "BackgroundColor", "Color", "TextDecorationLine", "TextDecorationColor", "TextDecorationStyle"]

    /// An anonymous line that holds `component` as its one member, or `component` itself.
    static func asMember(_ component: IRComponent) -> IRComponent {
        let children = component.children ?? []
        switch component.pseudos {
        case .none, .some(.null): break
        case .some(.object(let bag)) where bag.isEmpty: break
        default: return component
        }
        guard let meta = component.meta, meta.runs?.isEmpty == false,
              !children.isEmpty else { return component }
        let own = component.properties
        guard own.contains(where: isFill), own.allSatisfy({ textOnly.contains($0.type) }),
              children.allSatisfy(InlineTagShrinkToFit.isInlineLevel),
              // Without a second fill there is no edge between the two to see.
              children.contains(where: { $0.properties.contains(where: isFill) }),
              InlineTagShrinkToFit.isInlineLevel(component) else { return component }
        // The member says what its tag already meant. That keeps this from running again
        // on the member itself, should the paragraph decline it and draw it as a box.
        let inline = IRProperty(type: "Display", data: .string("INLINE"))
        let member = IRComponent(id: component.id, name: component.name, properties: own + [inline],
                                 selectors: component.selectors, media: component.media,
                                 children: children, slot: component.slot, text: component.text,
                                 pseudos: nil, meta: meta, variables: component.variables)
        return IRComponent(id: component.id + "-line", name: component.name + "-line",
                           properties: [], selectors: nil, media: nil, children: [member],
                           slot: nil, text: nil, pseudos: nil,
                           meta: IRMeta(lang: meta.lang, runs: [IRRun(child: component.name)])).made
    }

    private static func isFill(_ property: IRProperty) -> Bool { property.type == "BackgroundColor" }
}
