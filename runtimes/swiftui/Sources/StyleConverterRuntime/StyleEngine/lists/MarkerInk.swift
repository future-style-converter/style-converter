//
//  MarkerInk.swift
//  StyleEngine/lists — wave 60 (li-marker-with-a-colour-is-drawn-plain).
//
//  css-lists-3 §3.1.1: the marker box inherits from its list item, and `li::marker`
//  may give it a colour and a font of its own. The marker of a list was drawn in the
//  colour and the weight of the page: blue bold numbers came out thin and black.
//
//  Drawn: `color` and `font-weight`, on the numbers and on the painted dots.
//

import SwiftUI

struct MarkerInk: ViewModifier, Equatable {

    var color: Color?
    var weight: Font.Weight?
    /// In a second copy of the list (StickyGhost) the marker of an item that is not seen there.
    var isUnseen = false

    /// What the marker of `item` is drawn with, in a list that hands down `inherited`.
    static func of(_ item: IRComponent, inherited: [IRProperty], enabled: Bool) -> MarkerInk {
        guard enabled else { return MarkerInk() }
        var properties = InheritedText.merge(own: item.properties, inherited: inherited)
        if let own = item.pseudos?["marker"]?["properties"]?.objectValue {
            properties += PseudoDeclarations.typed(own.filter { ["color", "font-weight"].contains($0.key) }, role: "marker", em: 16)
        }
        let text = StyleBuilder.build(from: properties.filter { $0.type == "Color" || $0.type == "FontWeight" }).text
        // Round 8: without a colour the black of the text beside it, not the dark grey of SwiftUI.
        return MarkerInk(color: text.color ?? WPTCanvas.textInk, weight: text.fontWeight)
    }

    @ViewBuilder func body(content: Content) -> some View {
        if isUnseen { inked(content).opacity(0) } else { inked(content) }
    }

    @ViewBuilder private func inked(_ content: Content) -> some View {
        switch (color, weight) {
        case (nil, nil): content
        case (let ink?, nil): content.foregroundColor(ink)
        case (nil, let weight?): content.fontWeight(weight)
        case (let ink?, let weight?): content.foregroundColor(ink).fontWeight(weight)
        }
    }
}
