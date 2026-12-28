//
//  MarkerLetters.swift
//  StyleEngine/lists — wave 60, round 8.
//
//  css-lists-3 §3.1.1: the marker box inherits from its list item. A number was drawn in Inter and in the size of the
//  list: beside an item in Georgia, or in one of 24px, it was the number of another text. Dots grow with the item too.
//
//  Twin: ListMarkerOwnStyle.kt on Compose.
//

import SwiftUI
import UIKit

struct MarkerLetters: Equatable {

    /// The font size of the item.
    var size: CGFloat
    /// The face of the item; nil is the bundled Inter.
    var face: String?
    /// The room behind a number: the space of its own suffix (css-counter-styles-3 §6.1). Nil keeps the measured one.
    var space: CGFloat?

    /// The letters of the marker of `item`, in a list of `listSize` that hands down `inherited`.
    static func of(_ item: IRComponent, inherited: [IRProperty], listSize: CGFloat, enabled: Bool) -> MarkerLetters {
        guard enabled else { return MarkerLetters(size: listSize) }
        let kinds: Set<String> = ["FontFamily", "FontSize", "FontWeight", "FontStyle", "FontStretch"]
        let all = InheritedText.merge(own: item.properties, inherited: inherited).filter { kinds.contains($0.type) }
        var text = StyleBuilder.build(from: all).text
        let own: CGFloat? = item.properties.contains { $0.type == "FontSize" } ? text.fontSize : nil
        InstalledNamedFonts.apply(to: &text, properties: all, enabled: true)
        let face = SystemUiLine.isFirstFamily(inherited) && text.fontFaceName == nil ? SystemUiLine.faceName : text.fontFaceName
        let base = own ?? listSize
        let size = ownSize(item, base) ?? base
        guard face != nil || size != listSize else { return MarkerLetters(size: size) }
        let font = SystemUiLine.uiFont(name: face ?? "Inter", size: size)
        return MarkerLetters(size: size, face: face, space: font.map { (" " as NSString).size(withAttributes: [.font: $0]).width })
    }

    /// `::marker { font-size }`; em and % count from the size of the item.
    private static func ownSize(_ item: IRComponent, _ base: CGFloat) -> CGFloat? {
        guard let said = item.pseudos?["marker"]?["properties"]?["font-size"]?.stringValue?.lowercased() else { return nil }
        let share: Double? = PseudoValues.percent(said).map { $0 / 100 * Double(base) }
        return (PseudoValues.px(said, Double(base)) ?? share).map { CGFloat($0) }
    }

    /// The room behind `marker` where `measured` is the one of 16px Inter.
    func gap(_ measured: CGFloat, _ type: ListMarkerType) -> CGFloat {
        guard let space, measured > 0, ![.disc, .circle, .square, .custom].contains(type) else { return measured }
        return space
    }
}
