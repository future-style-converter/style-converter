//
//  ClampBox.swift
//  StyleEngine/layout — wave 60 (a-clamped-card-text-is-drawn-as-a-flex-column).
//
//  `display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 3` is how every
//  page cuts a card's text. The wire carries `-webkit-box` as FLEX. But a browser lays such a
//  box out as an ordinary block with a clamp on its lines (css-overflow-4 §5.1, compatibility
//  note): its text, its links and its pictures share lines, and the third line ends in "…".
//  As a flex column every link was a row of its own and nothing was cut.
//  `box-orient` stays: it has no effect on a block, and tells the clamp that its mark follows
//  the last letter that fits, not the last word (GreedyLineBreaker.Clamp.byLetter).
//
//  Twin: layout/ClampBox.kt on Compose.
//

import Foundation

enum ClampBox {

    static func applied(_ root: IRComponent) -> IRComponent {
        let out = asBlock(root)
        return out.children.map { out.withChildren($0.map(applied)) } ?? out
    }

    /// `component` as a block of text, or itself without all three declarations.
    static func asBlock(_ component: IRComponent) -> IRComponent {
        let inline: Bool
        switch MarginCollapse.rawDisplayKeyword(component) {
        case "FLEX": inline = false
        case "INLINE_FLEX": inline = true
        default: return component
        }
        guard let orient = component.properties.last(where: { $0.type == "BoxOrient" }),
              ValueExtractors.normalize(ValueExtractors.extractKeyword(orient.data)) == "VERTICAL",
              LineClampExtractor.extract(from: component.properties)?.lines != nil else { return component }
        let display = IRProperty(type: "Display", data: .string(inline ? "INLINE_BLOCK" : "FLOW_ROOT"))
        return component.withProperties(component.properties.map { $0.type == "Display" ? display : $0 })
    }
}
