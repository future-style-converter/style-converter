//
//  ShadowOfCutBox.swift
//  StyleEngine/effects/shadow — wave 60 (a-box-that-cuts-its-content-cuts-its-shadow).
//
//  css-overflow-3 §3: `overflow` cuts the content of a box, not what the box paints around
//  itself. The shadow was drawn on the box and then cut with it, so a card with
//  `overflow: hidden; box-shadow: ...` and every text field had none. Its outer shadows are
//  therefore drawn behind the cut box. An inset one is inside and stays where it was.
//
//  A box that is faded, filtered, masked, clipped or blended keeps the old order: those take
//  the shadow with them (css-color-4 §3.3), and they stand inside of the cut here.
//

import Foundation

enum ShadowOfCutBox {

    static func isCut(_ style: ComponentStyle) -> Bool {
        guard StyleBuilder.ownOverflowClips(style.visibility), style.boxShadow?.layers.contains(where: { !$0.inset }) == true
        else { return false }
        if let word = style.visibility?.visibility, word != .visible { return false }
        // Wave 63: with a drop-shadow() all but the mask come after the cut (engineShadowOfWhole).
        if style.castsShadow { return style.mask == nil }
        return (style.opacity?.alpha ?? 1) >= 1 && style.filter == nil && style.mask == nil && style.clipPath == nil && style.blend == nil
    }

    /// The shadows drawn on the box itself.
    static func inChain(_ style: ComponentStyle) -> BoxShadowConfig? { isCut(style) ? only(style.boxShadow, inset: true) : style.boxShadow }

    /// The ones drawn behind the cut box.
    static func outside(_ style: ComponentStyle) -> BoxShadowConfig? { isCut(style) ? only(style.boxShadow, inset: false) : nil }

    private static func only(_ config: BoxShadowConfig?, inset: Bool) -> BoxShadowConfig? {
        guard var out = config else { return nil }
        out.layers.removeAll { $0.inset != inset }
        return out.layers.isEmpty ? nil : out
    }
}
