//
//  PseudoWithoutBox.swift
//  StyleEngine/content — wave 60 (S2).
//
//  `*, *::before, *::after { box-sizing: border-box }` puts a `before` and an
//  `after` entry on every element of a page. Without `content` neither makes a
//  box (css-content-3 §2: `normal` computes to `none` there), but many readers
//  ask only whether an entry is there, and then leave their path: no line for a
//  sentence, no rule for an empty block, no corner of its own.
//  So such entries go away once, when the tree is composed.
//
//  `content: ""` does make a box and stays. `marker` is not touched: it exists
//  without `content` (css-lists-3 §3).
//
//  Twin: content/PseudoWithoutBox.kt on Compose, same rules.
//

import Foundation

enum PseudoWithoutBox {

    private static let roles: Set<String> = ["before", "after"]

    /// `component` without the entries that generate nothing; the same value
    /// when there are none. Its children are not looked at.
    static func dropped(_ component: IRComponent) -> IRComponent {
        guard case .object(let bag)? = component.pseudos else { return component }
        let kept = bag.filter { role, entry in
            guard roles.contains(role), case .object(let declarations) = entry else { return true }
            // The bucket is `{ properties: { content: … }, _text }`.
            return PositionedPseudo.generates(declarations["properties"]?.objectValue ?? declarations)
        }
        guard kept.count != bag.count else { return component }
        return IRComponent(id: component.id, name: component.name, properties: component.properties,
                           selectors: component.selectors, media: component.media,
                           children: component.children, slot: component.slot, text: component.text,
                           pseudos: kept.isEmpty ? nil : .object(kept), meta: component.meta,
                           variables: component.variables)
    }
}
